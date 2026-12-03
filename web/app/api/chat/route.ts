import { createOpenAI } from "@ai-sdk/openai";
import { convertToModelMessages, stepCountIs, streamText, type UIMessage } from "ai";
import { SYSTEM_PROMPT, connectSababaCore, policyTool } from "@/lib/agent";
import { getAppSecrets } from "@/lib/secrets";

export const runtime = "nodejs";
export const maxDuration = 60;

export async function POST(req: Request) {
  const { messages }: { messages: UIMessage[] } = await req.json();

  const secrets = await getAppSecrets();
  const openai = createOpenAI({ apiKey: secrets.OPENAI_API_KEY });

  // Kotlin MCP server: meeting points, entry rules, Schengen, offsite drafts.
  const sababaCore = await connectSababaCore();
  const coreTools = await sababaCore.tools();

  const result = streamText({
    model: openai(process.env.SABABA_MODEL ?? "gpt-5-mini"),
    instructions: SYSTEM_PROMPT,
    messages: await convertToModelMessages(messages),
    tools: {
      ...coreTools,
      search_travel_policy: policyTool(secrets.OPENAI_API_KEY),
    },
    stopWhen: stepCountIs(8),
    onFinish: async () => {
      await sababaCore.close();
    },
    onError: async ({ error }) => {
      console.error("chat stream failed", error);
      await sababaCore.close();
    },
  });

  return result.toUIMessageStreamResponse();
}
