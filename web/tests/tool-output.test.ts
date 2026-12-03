import { describe, expect, it } from "vitest";
import { parseToolJson } from "@/lib/tool-output";

describe("parseToolJson", () => {
  it("extracts JSON from an MCP text content block", () => {
    const out = { content: [{ type: "text", text: '{"options":[],"rejected":[]}' }] };
    expect(parseToolJson(out)).toEqual({ options: [], rejected: [] });
  });

  it("returns undefined for errors and non-MCP shapes", () => {
    expect(parseToolJson({ content: [{ type: "text", text: "Nights must be between 1 and 10" }], isError: true })).toBeUndefined();
    expect(parseToolJson([{ source: "a.md" }])).toBeUndefined();
    expect(parseToolJson(null)).toBeUndefined();
  });
});
