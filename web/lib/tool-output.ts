/** Shapes returned by the Kotlin MCP server (see core-mcp/.../domain). */
export type EntryStatus = "HOME" | "VISA_FREE" | "E_VISA" | "VISA_REQUIRED";

export type MeetingOption = {
  city: { code: string; name: string; countryCode: string; hotelPerNightEur: number; tags: string[] };
  groupTotalEur: number;
  avgPerPersonEur: number;
  maxOneWayHours: number;
  travelHoursSpread: number;
  score: number;
  perPerson: { name: string; origin: string; hotelEur: number; totalEur: number; entry: EntryStatus }[];
  warnings: string[];
};

export type MeetingResult = { options: MeetingOption[]; rejected: { city: string; reason: string }[] };

/**
 * MCP tools return `{ content: [{ type: "text", text: "<json>" }], isError? }`.
 * Pull the JSON payload out, or return undefined for anything else.
 */
export function parseToolJson<T = unknown>(output: unknown): T | undefined {
  if (!output || typeof output !== "object") return undefined;
  const content = (output as { content?: unknown }).content;
  if (!Array.isArray(content)) return undefined;
  const text = content.find((c): c is { type: "text"; text: string } => c?.type === "text" && typeof c.text === "string");
  if (!text) return undefined;
  try {
    return JSON.parse(text.text) as T;
  } catch {
    return undefined;
  }
}
