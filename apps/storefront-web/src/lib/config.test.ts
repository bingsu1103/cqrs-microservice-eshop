import { describe, expect, it } from "vitest";
import { loadConfig } from "./config";

const valid = {
  APP_BASE_URL: "http://localhost:3000",
  API_GATEWAY_URL: "http://localhost:8080",
  KEYCLOAK_ISSUER: "http://localhost:8081/realms/eshop-dev",
  KEYCLOAK_CLIENT_ID: "storefront-bff",
  KEYCLOAK_CLIENT_SECRET: "secret",
  REDIS_URL: "redis://localhost:6379",
  SESSION_SECRET: "a-secure-development-secret-32-chars",
};

describe("loadConfig", () => {
  it("loads secure defaults", () => {
    const config = loadConfig(valid);
    expect(config.sessionIdleSeconds).toBe(1800);
    expect(config.sessionAbsoluteSeconds).toBe(28800);
    expect(config.issuer).not.toMatch(/\/$/);
  });

  it("rejects missing and weak secrets", () => {
    expect(() => loadConfig({ ...valid, SESSION_SECRET: "short" })).toThrow(/32 characters/);
    expect(() => loadConfig({ ...valid, KEYCLOAK_CLIENT_ID: "" })).toThrow(/KEYCLOAK_CLIENT_ID/);
  });

  it("rejects invalid timeout", () => {
    expect(() => loadConfig({ ...valid, SESSION_IDLE_SECONDS: "zero" })).toThrow(/positive integer/);
    expect(() => loadConfig({ ...valid, APP_BASE_URL: "not-a-url" })).toThrow(/absolute URL/);
  });
});
