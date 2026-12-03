import { readdir, readFile } from "node:fs/promises";
import path from "node:path";
import { MemoryVectorStore } from "@langchain/classic/vectorstores/memory";
import { Document } from "@langchain/core/documents";
import type { EmbeddingsInterface } from "@langchain/core/embeddings";
import { OpenAIEmbeddings } from "@langchain/openai";
import { RecursiveCharacterTextSplitter } from "@langchain/textsplitters";

/**
 * LangChain RAG over the client's own documents: company travel policy,
 * offsite playbook, approval rules. In production the loader would read
 * from S3 / Confluence and the store would be pgvector or OpenSearch;
 * the pilot keeps an in-memory store built on first use.
 */
export const POLICY_DIR = path.join(/*turbopackIgnore: true*/ process.cwd(), "data", "policies");

export type PolicyHit = { source: string; section: string; text: string; score: number };

export async function loadPolicyDocuments(dir: string = POLICY_DIR): Promise<Document[]> {
  const files = (await readdir(dir)).filter((f) => f.endsWith(".md")).sort();
  // One Document per "## " section, so every chunk can cite "acme-travel-policy.md > Hotels".
  const sections = (
    await Promise.all(
      files.map(async (file) => splitIntoSections(file, await readFile(path.join(/*turbopackIgnore: true*/ dir, file), "utf8"))),
    )
  ).flat();

  const splitter = RecursiveCharacterTextSplitter.fromLanguage("markdown", { chunkSize: 600, chunkOverlap: 80 });
  return splitter.splitDocuments(sections);
}

function splitIntoSections(source: string, markdown: string): Document[] {
  const title = /^#\s+(.+)$/m.exec(markdown)?.[1] ?? source;
  return markdown
    .split(/^(?=##\s)/m)
    .map((block) => block.trim())
    .filter(Boolean)
    .map((block) => {
      const section = /^##\s+(.+)$/m.exec(block)?.[1] ?? "General";
      return new Document({ pageContent: block, metadata: { source, title, section } });
    });
}

export async function buildPolicyStore(embeddings: EmbeddingsInterface, dir?: string): Promise<MemoryVectorStore> {
  return MemoryVectorStore.fromDocuments(await loadPolicyDocuments(dir), embeddings);
}

export async function searchPolicy(store: MemoryVectorStore, query: string, k = 4): Promise<PolicyHit[]> {
  const results = await store.similaritySearchWithScore(query, k);
  return results.map(([doc, score]) => ({
    source: String(doc.metadata.source),
    section: String(doc.metadata.section),
    text: doc.pageContent,
    score: Math.round(score * 1000) / 1000,
  }));
}

let storePromise: Promise<MemoryVectorStore> | undefined;

/** One shared index per server process; embeddings are created with the key from Secrets Manager. */
export function getPolicyStore(openAiApiKey: string): Promise<MemoryVectorStore> {
  storePromise ??= buildPolicyStore(
    new OpenAIEmbeddings({ apiKey: openAiApiKey, model: "text-embedding-3-small" }),
  ).catch((err) => {
    storePromise = undefined;
    throw err;
  });
  return storePromise;
}
