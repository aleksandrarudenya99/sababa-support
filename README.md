# Sababa Core

**AI planning core for distributed-team offsites.** Given who is travelling and from where, it finds the fairest and cheapest city to meet, checks entry rules and the Schengen 90/180 rule for every passport, applies the company's travel policy and drafts the offsite.

The core is a **Kotlin MCP server**, so any MCP client can use it: the bundled Next.js planner, Claude Desktop, Cursor, or a partner's own backend (embedded travel planning for HR, workation or event platforms).

> Pilot / portfolio project. Flight prices, hotel prices and entry rules are **demo data**: simplified and not verified. Do not use them for real travel decisions.

![CI](https://github.com/aleksandrarudenya99/sababa-support/actions/workflows/ci.yml/badge.svg)

## Screenshots

| Planner (desktop) | Mobile |
|---|---|
| ![Meeting points for a 4-person team](docs/screenshots/02-plan-desktop.png) | ![Mobile layout](docs/screenshots/03-plan-mobile.png) |

| Start screen | Policy retrieved by LangChain RAG |
|---|---|
| ![Start screen with example prompts](docs/screenshots/01-start.png) | ![Policy chunks with source, section and score](docs/screenshots/04-policy-rag.png) |

<sub>Real UI from `web/`. The chat stream is a recorded response: city numbers come from the core's formulas (`MockFlightQuoteProvider` + `MeetingPointFinder`), and the summary text stands in for the LLM.</sub>

## What it shows

| Piece | Tech | Where |
|---|---|---|
| Domain core exposed as tools | **MCP server** in Kotlin (Ktor + official Kotlin MCP SDK, HTTP/SSE) | [`core-mcp/`](core-mcp) |
| RAG over the client's own documents | **LangChain.js**: markdown loading, section-aware splitting, embeddings, vector store | [`web/lib/policy-rag.ts`](web/lib/policy-rag.ts) |
| Streaming agent + chat UI | **Vercel AI SDK**: `streamText`, multi-step tool calling, MCP client, `useChat`, tool-result cards | [`web/app`](web/app) |
| Secrets | **AWS Secrets Manager**: no API keys in the repo, `.env` or containers | [`web/lib/secrets.ts`](web/lib/secrets.ts) |

## Architecture

```mermaid
flowchart LR
  U[Travel manager] -->|chat| W[Next.js planner<br/>Vercel AI SDK]
  W -->|streamText + tools| LLM[(LLM)]
  W -->|MCP over SSE| K[Sababa Core<br/>Kotlin MCP server]
  W -->|search_travel_policy| R[LangChain RAG<br/>company policy docs]
  W -->|GetSecretValue| S[(AWS Secrets Manager)]
  C[Claude Desktop / Cursor /<br/>partner backend] -->|MCP| K
  K --> D[Domain: meeting points,<br/>entry rules, 90/180, drafts]
```

The business logic lives in plain Kotlin (`domain/`, `tools/`) with no SDK imports. `mcp/SababaMcpServer.kt` is a thin adapter, so upgrading the MCP SDK touches one file. Flight data and entry rules sit behind interfaces (`FlightQuoteProvider`, `EntryRules`), ready for real providers.

## MCP tools

| Tool | What it does |
|---|---|
| `find_meeting_points` | Ranks cities by group cost (round-trip flights + hotel) plus a fairness penalty for unequal travel time. Drops cities where someone needs a consular visa or the hotel is over the policy cap. Max 10 nights. |
| `check_entry` | Entry status for a passport and destination: home, visa-free, e-visa/ETA, visa required. |
| `schengen_days_left` | Rolling 90/180 calculation from previous stays; returns peak days, days left and the first overstay date. |
| `draft_offsite` | Per-person costs, a day-by-day agenda and open questions (visas, approvals). |
| `list_destinations` | Cities, countries, average team-hotel prices, tags. |

The planner adds one local tool, `search_travel_policy`, which runs LangChain retrieval over [`web/data/policies`](web/data/policies) (a fictional company, *Acme Cloud*), so the agent applies the company's hotel caps, budgets and approval rules before calling the core.

## Run locally

Requirements: JDK 21, Node 22, an AWS account.

**1. Store the LLM key in Secrets Manager (once)**

```bash
aws secretsmanager create-secret \
  --name sababa/core/dev \
  --secret-string '{"OPENAI_API_KEY":"<your key>"}'
```

The app reads it at runtime with the default AWS credential chain (SSO profile locally, IAM role in ECS/Lambda). The role only needs `secretsmanager:GetSecretValue` on that secret: see [`infra/iam-policy.json`](infra/iam-policy.json). The value is cached for 5 minutes, so rotation works without a redeploy.

**2. Start the Kotlin MCP server**

```bash
cd core-mcp
./gradlew run          # http://localhost:8081/sse, health: /health
```

**3. Start the planner**

```bash
cd web
cp .env.example .env.local   # only the secret *name*, region and MCP URL
npm install
npm run dev                  # http://localhost:3000
```

Or everything with Docker: `docker compose up --build` (mounts `~/.aws` read-only, no keys are passed in).

### Use the core from Claude Desktop

```json
{
  "mcpServers": {
    "sababa-core": {
      "command": "npx",
      "args": ["-y", "mcp-remote", "http://localhost:8081/sse"]
    }
  }
}
```

## Tests

```bash
cd core-mcp && ./gradlew test   # Schengen 90/180 edge cases, ranking, visa/policy filters, tool JSON contract
cd web && npm test              # Secrets loader (mocked AWS client), LangChain chunking + retrieval, MCP output parsing
```

CI runs both on every push ([`.github/workflows/ci.yml`](.github/workflows/ci.yml)).

## Example

> *Plan a 4-night offsite in April for Ania (Warsaw, PL passport), João (Lisbon, PT), Nino (Tbilisi, GE) and Pavel (Berlin, BY passport). Follow our travel policy.*

1. `search_travel_policy` → hotel cap 130 EUR/night, 900 EUR per person, no consular visas.
2. `find_meeting_points` with those limits → Schengen cities are filtered out (Pavel would need a visa); Belgrade and Tbilisi come out on top, with cost and fairness numbers per person.
3. `draft_offsite` for the chosen city → agenda and open questions for approval.

## Roadmap

- Real flight prices (Duffel / Amadeus) behind `FlightQuoteProvider`; keys from the same Secrets Manager secret.
- Verified entry data (e.g. Sherpa / Timatic) behind `EntryRules`.
- pgvector instead of the in-memory store, policies uploaded per client (multi-tenant).
- Streamable HTTP transport and OAuth for partner access to the MCP server.
- Embeddable widget: one `<script>` tag for HR and workation platforms.

## License

MIT
