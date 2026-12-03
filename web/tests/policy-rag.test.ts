import { SyntheticEmbeddings } from "@langchain/core/utils/testing";
import { describe, expect, it } from "vitest";
import { buildPolicyStore, loadPolicyDocuments, searchPolicy } from "@/lib/policy-rag";

describe("policy RAG (LangChain)", () => {
  it("splits the policy markdown into chunks tagged with source and section", async () => {
    const docs = await loadPolicyDocuments();
    expect(docs.length).toBeGreaterThan(4);
    expect(new Set(docs.map((d) => d.metadata.source))).toEqual(new Set(["acme-travel-policy.md", "offsite-playbook.md"]));
    expect(docs.some((d) => d.metadata.section === "Hotels" && d.pageContent.includes("130 EUR"))).toBe(true);
    expect(docs.every((d) => d.pageContent.length <= 600)).toBe(true);
  });

  it("returns k hits with citations from an in-memory store", async () => {
    const store = await buildPolicyStore(new SyntheticEmbeddings({ vectorSize: 64 }));
    const hits = await searchPolicy(store, "hotel cap per night", 3);
    expect(hits).toHaveLength(3);
    for (const hit of hits) {
      expect(hit.source).toMatch(/\.md$/);
      expect(hit.text.length).toBeGreaterThan(0);
      expect(typeof hit.score).toBe("number");
    }
  });
});
