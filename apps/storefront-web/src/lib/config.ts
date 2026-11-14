import "server-only";

export type AppConfig = {
  appBaseUrl: string;
  gatewayUrl: string;
  issuer: string;
  clientId: string;
  clientSecret: string;
  redisUrl: string;
  sessionSecret: string;
  sessionIdleSeconds: number;
  sessionAbsoluteSeconds: number;
  secureCookies: boolean;
  production: boolean;
};

type Environment = Record<string, string | undefined>;

function required(env: Environment, name: string): string {
  const value = env[name]?.trim();
  if (!value) throw new Error(`Missing required environment variable: ${name}`);
  return value;
}

function positiveInteger(env: Environment, name: string, fallback: number): number {
  const raw = env[name];
  if (!raw) return fallback;
  const value = Number(raw);
  if (!Number.isSafeInteger(value) || value <= 0) {
    throw new Error(`${name} must be a positive integer`);
  }
  return value;
}

function url(value: string, name: string): string {
  try {
    return new URL(value).toString().replace(/\/$/, "");
  } catch {
    throw new Error(`${name} must be an absolute URL`);
  }
}

export function loadConfig(env: Environment = process.env): AppConfig {
  const sessionSecret = required(env, "SESSION_SECRET");
  if (sessionSecret.length < 32) throw new Error("SESSION_SECRET must contain at least 32 characters");
  const appBaseUrl = url(required(env, "APP_BASE_URL"), "APP_BASE_URL");
  return {
    appBaseUrl,
    gatewayUrl: url(required(env, "API_GATEWAY_URL"), "API_GATEWAY_URL"),
    issuer: url(required(env, "KEYCLOAK_ISSUER"), "KEYCLOAK_ISSUER"),
    clientId: required(env, "KEYCLOAK_CLIENT_ID"),
    clientSecret: required(env, "KEYCLOAK_CLIENT_SECRET"),
    redisUrl: required(env, "REDIS_URL"),
    sessionSecret,
    sessionIdleSeconds: positiveInteger(env, "SESSION_IDLE_SECONDS", 1800),
    sessionAbsoluteSeconds: positiveInteger(env, "SESSION_ABSOLUTE_SECONDS", 28800),
    secureCookies: new URL(appBaseUrl).protocol === "https:",
    production: env.NODE_ENV === "production",
  };
}

let cached: AppConfig | undefined;
export function appConfig(): AppConfig {
  cached ??= loadConfig();
  return cached;
}
