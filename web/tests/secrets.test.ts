import { GetSecretValueCommand } from "@aws-sdk/client-secrets-manager";
import { afterEach, describe, expect, it, vi } from "vitest";
import { getAppSecrets, loadSecrets, resetSecretsCache, secretId } from "@/lib/secrets";

const clientReturning = (SecretString?: string) => ({ send: vi.fn().mockResolvedValue({ SecretString }) });

describe("AWS Secrets Manager loader", () => {
  afterEach(() => {
    resetSecretsCache();
    vi.unstubAllEnvs();
  });

  it("requests the configured secret id and parses JSON", async () => {
    const client = clientReturning(JSON.stringify({ OPENAI_API_KEY: "sk-test" }));
    const secrets = await loadSecrets(client as never, "sababa/core/test");

    expect(secrets.OPENAI_API_KEY).toBe("sk-test");
    const command = client.send.mock.calls[0][0] as GetSecretValueCommand;
    expect(command.input.SecretId).toBe("sababa/core/test");
  });

  it("names missing keys without leaking values", async () => {
    const client = clientReturning(JSON.stringify({ OTHER: "super-secret-value" }));
    const err = await loadSecrets(client as never, "id").catch((e: Error) => e);
    expect(String(err)).toContain("OPENAI_API_KEY");
    expect(String(err)).not.toContain("super-secret-value");
  });

  it("rejects non-JSON and binary secrets", async () => {
    await expect(loadSecrets(clientReturning("not json") as never, "id")).rejects.toThrow(/not valid JSON/);
    await expect(loadSecrets(clientReturning(undefined) as never, "id")).rejects.toThrow(/no SecretString/);
  });

  it("caches the secret between requests", async () => {
    vi.stubEnv("SABABA_SECRET_ID", "sababa/core/test");
    const client = clientReturning(JSON.stringify({ OPENAI_API_KEY: "sk-test" }));
    await Promise.all([getAppSecrets(client as never), getAppSecrets(client as never)]);
    await getAppSecrets(client as never);
    expect(client.send).toHaveBeenCalledTimes(1);
  });

  it("fails fast when SABABA_SECRET_ID is missing", () => {
    vi.stubEnv("SABABA_SECRET_ID", "");
    expect(() => secretId()).toThrow(/SABABA_SECRET_ID/);
  });
});
