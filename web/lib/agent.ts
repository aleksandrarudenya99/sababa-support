import { createMCPClient } from "@ai-sdk/mcp";
import { tool } from "ai";
import { z } from "zod";
import { getPolicyStore, searchPolicy } from "./policy-rag";

export const SYSTEM_PROMPT = `You are Sababa, a travel planner for distributed teams (B2B "Teams" offsites).

How you work:
- Use the Sababa Core tools for anything factual: destinations, meeting points, entry rules, Schengen 90/180, offsite drafts. Never invent prices or entry rules.
- Before recommending a city, call search_travel_policy for the company's limits (hotel cap, budget, approvals) and pass those limits into find_meeting_points.
- Trips are capped at 10 nights.
- When someone holds a non-EU passport and the city is in Schengen, mention the 90/180 rule and offer schengen_days_left.
- Prefer fairness: explain the trade-off between total cost and how unequal the travel times are.
- Reply in the user's language, in plain text without markdown (the UI shows tool results as cards). Be concise: a short recommendation, then the key numbers.
- Entry data is DEMO data: always add that people must confirm requirements with official sources.`;

export function mcpUrl(): string {
  return process.env.SABABA_MCP_URL ?? "http://localhost:8081/sse";
}

export async function connectSababaCore() {
  return createMCPClient({ transport: { type: "sse", url: mcpUrl() } });
}

export function policyTool(openAiApiKey: string) {
  return tool({
    description:
      "Search the client's company travel policy and offsite playbook (LangChain RAG). " +
      "Use it for hotel caps, budgets per person, approval rules, booking windows and offsite guidelines.",
    inputSchema: z.object({
      query: z.string().describe("What to look up, e.g. 'hotel cap per night for offsites'"),
    }),
    execute: async ({ query }) => {
      const store = await getPolicyStore(openAiApiKey);
      return searchPolicy(store, query, 4);
    },
  });
}
