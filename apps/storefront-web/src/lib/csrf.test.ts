import { describe, expect, it } from "vitest";
import { isTrustedMutationRequest, issueCsrfToken, verifyCsrfToken } from "./csrf";
import type { ServerSession } from "./session";

function session(): ServerSession {
  return {
    id: "id", accessToken: "access", refreshToken: "refresh", idToken: "id-token",
    accessTokenExpiresAt: 1, refreshTokenExpiresAt: 2, createdAt: 0, lastSeenAt: 0,
    user: { subject: "user", roles: [] },
  };
}

describe("CSRF", () => {
  it("stores only a token hash and validates the token", () => {
    const value = session();
    const token = issueCsrfToken(value);
    expect(value.csrfHash).not.toBe(token);
    expect(verifyCsrfToken(value, token)).toBe(true);
    expect(verifyCsrfToken(value, "wrong")).toBe(false);
  });
  it("requires the configured origin and same-site browser context", () => {
    const trusted = new Request("http://localhost/api", { headers: {
      origin: "https://shop.example.com", "sec-fetch-site": "same-origin",
    } });
    const evil = new Request("http://localhost/api", { headers: {
      origin: "https://evil.example", "sec-fetch-site": "cross-site",
    } });
    expect(isTrustedMutationRequest(trusted, "https://shop.example.com")).toBe(true);
    expect(isTrustedMutationRequest(evil, "https://shop.example.com")).toBe(false);
  });
});
