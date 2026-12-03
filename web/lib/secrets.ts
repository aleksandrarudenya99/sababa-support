import { GetSecretValueCommand, SecretsManagerClient } from "@aws-sdk/client-secrets-manager";
import { z } from "zod";

/**
 * All provider keys live in one AWS Secrets Manager secret (JSON).
 * The app only knows the secret's name/ARN; credentials come from the
 * standard AWS chain (IAM role on ECS/Lambda/EC2, SSO profile locally).
 *
 * Secret value example:
 *   { "OPENAI_API_KEY": "..." }
 */
export const AppSecretsSchema = z.object({
  OPENAI_API_KEY: z.string().min(1),
});

export type AppSecrets = z.infer<typeof AppSecretsSchema>;

type SecretsClient = Pick<SecretsManagerClient, "send">;

const CACHE_TTL_MS = 5 * 60 * 1000;
let cache: { value: AppSecrets; expiresAt: number } | undefined;
let inFlight: Promise<AppSecrets> | undefined;

export function secretId(): string {
  const id = process.env.SABABA_SECRET_ID;
  if (!id) {
    throw new Error("SABABA_SECRET_ID is not set: point it at the Secrets Manager secret name or ARN.");
  }
  return id;
}

export async function loadSecrets(
  client: SecretsClient = new SecretsManagerClient({}),
  id: string = secretId(),
): Promise<AppSecrets> {
  const res = await client.send(new GetSecretValueCommand({ SecretId: id }));
  if (!res.SecretString) {
    throw new Error(`Secret ${id} has no SecretString (binary secrets are not supported).`);
  }
  let parsed: unknown;
  try {
    parsed = JSON.parse(res.SecretString);
  } catch {
    throw new Error(`Secret ${id} is not valid JSON.`);
  }
  const result = AppSecretsSchema.safeParse(parsed);
  if (!result.success) {
    // Never log the secret itself, only which keys are missing.
    const missing = result.error.issues.map((i) => i.path.join(".")).join(", ");
    throw new Error(`Secret ${id} is missing required keys: ${missing}`);
  }
  return result.data;
}

/** Cached for 5 minutes so rotation is picked up without a redeploy. */
export async function getAppSecrets(client?: SecretsClient): Promise<AppSecrets> {
  if (cache && cache.expiresAt > Date.now()) return cache.value;
  inFlight ??= loadSecrets(client)
    .then((value) => {
      cache = { value, expiresAt: Date.now() + CACHE_TTL_MS };
      return value;
    })
    .finally(() => {
      inFlight = undefined;
    });
  return inFlight;
}

export function resetSecretsCache() {
  cache = undefined;
  inFlight = undefined;
}
