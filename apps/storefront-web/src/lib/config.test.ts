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
    expect(config.secureCookies).toBe(false);
    expect(config.issuer).not.toMatch(/\/$/);
  });

  it("enables secure host cookies only for an HTTPS public URL", () => {
    expect(loadConfig({ ...valid, APP_BASE_URL: "https://shop.example.com" }).secureCookies).toBe(true);
    expect(loadConfig({ ...valid, APP_BASE_URL: "http://127.0.0.1:3000", NODE_ENV: "production" }).secureCookies).toBe(false);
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
