"use client";

import type { UIMessage } from "ai";
import { parseToolJson, type MeetingResult } from "@/lib/tool-output";

type Part = UIMessage["parts"][number];

const TOOL_LABELS: Record<string, string> = {
  find_meeting_points: "Finding fair meeting points",
  check_entry: "Checking entry rules",
  schengen_days_left: "Counting Schengen days",
  draft_offsite: "Drafting the offsite",
  list_destinations: "Loading destinations",
  search_travel_policy: "Reading the travel policy",
};

export function MessageView({ message }: { message: UIMessage }) {
  return (
    <div className={`msg ${message.role}`}>
      {message.parts.map((part, i) => (
        <PartView key={i} part={part} />
      ))}
    </div>
  );
}

function PartView({ part }: { part: Part }) {
  if (part.type === "text") return <p className="text">{part.text}</p>;

  const tool = toToolInfo(part);
  if (!tool) return null;

  const label = TOOL_LABELS[tool.name] ?? tool.name;
  if (tool.state === "output-error") return <div className="tool error">✕ {label}: {tool.errorText}</div>;
  if (tool.state !== "output-available") return <div className="tool pending">⋯ {label}</div>;

  if (tool.name === "find_meeting_points") {
    const result = parseToolJson<MeetingResult>(tool.output);
    if (result) return <MeetingCards result={result} />;
  }

  return (
    <details className="tool done">
      <summary>✓ {label}</summary>
      <pre>{JSON.stringify(parseToolJson(tool.output) ?? tool.output, null, 2)}</pre>
    </details>
  );
}

type ToolInfo = { name: string; state: string; output?: unknown; errorText?: string };

function toToolInfo(part: Part): ToolInfo | undefined {
  // MCP tools arrive as dynamic tools; locally defined tools as `tool-<name>`.
  if (part.type === "dynamic-tool") {
    return { name: part.toolName, state: part.state, output: part.output, errorText: part.errorText };
  }
  if (part.type.startsWith("tool-") && "state" in part) {
    const p = part as unknown as ToolInfo & { type: string };
    return { name: part.type.slice(5), state: p.state, output: p.output, errorText: p.errorText };
  }
  return undefined;
}

function MeetingCards({ result }: { result: MeetingResult }) {
  return (
    <div className="cards">
      {result.options.map((o, i) => (
        <article key={o.city.code} className="card">
          <header>
            <span className="rank">#{i + 1}</span>
            <strong>{o.city.name}</strong>
            <span className="muted">{o.city.countryCode}</span>
          </header>
          <dl>
            <div><dt>Group total</dt><dd>€{o.groupTotalEur.toLocaleString()}</dd></div>
            <div><dt>Per person</dt><dd>€{o.avgPerPersonEur}</dd></div>
            <div><dt>Longest trip</dt><dd>{o.maxOneWayHours} h</dd></div>
            <div><dt>Fairness gap</dt><dd>{o.travelHoursSpread} h</dd></div>
          </dl>
          <ul className="people">
            {o.perPerson.map((p) => (
              <li key={p.name}>
                {p.name} <span className="muted">from {p.origin}</span> — €{p.totalEur}
                {p.entry !== "VISA_FREE" && p.entry !== "HOME" && <span className="flag">{p.entry.replace("_", " ")}</span>}
              </li>
            ))}
          </ul>
          {o.warnings.length > 0 && <p className="warn">{o.warnings.join(" · ")}</p>}
        </article>
      ))}
      {result.rejected.length > 0 && (
        <details className="rejected">
          <summary>Filtered out: {result.rejected.length} cities</summary>
          <ul>
            {result.rejected.map((r) => (
              <li key={r.city}>
                <strong>{r.city}</strong> <span className="muted">{r.reason}</span>
              </li>
            ))}
          </ul>
        </details>
      )}
    </div>
  );
}
