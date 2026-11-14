import { afterEach, describe, expect, it, vi } from "vitest";

vi.mock("jose", () => ({
  createRemoteJWKSet: vi.fn(() => "jwks"),
  jwtVerify: vi.fn(async () => ({ payload: {
    sub: "user-1", nonce: "nonce", preferred_username: "an", email: "an@example.com",
    name: "Gia An", realm_access: { roles: ["customer", 123] },
  } })),
}));

import { authorizationUrl, exchangeCode, refreshSession, revokeSession, safeReturnTo } from "./oidc";

const config = {
  appBaseUrl: "http://localhost:3000", gatewayUrl: "http://localhost:8080",
  issuer: "http://localhost:8081/realms/eshop-dev", clientId: "storefront-bff",
  clientSecret: "secret", redisUrl: "redis://localhost:6379",
  sessionSecret: "a-secure-development-secret-32-chars", sessionIdleSeconds: 1800,
  sessionAbsoluteSeconds: 28800, secureCookies: false, production: false,
};

describe("OIDC authorization", () => {
  afterEach(() => vi.unstubAllGlobals());

  it("uses Authorization Code, PKCE, state and nonce", () => {
    const url = authorizationUrl({
      state: "state", nonce: "nonce", codeVerifier: "verifier", returnTo: "/", createdAt: 0,
    }, config);
    expect(url.searchParams.get("response_type")).toBe("code");
    expect(url.searchParams.get("code_challenge_method")).toBe("S256");
    expect(url.searchParams.get("code_challenge")).toBeTruthy();
    expect(url.searchParams.get("state")).toBe("state");
    expect(url.searchParams.get("nonce")).toBe("nonce");
    expect(url.searchParams.get("redirect_uri")).toBe("http://localhost:3000/api/auth/callback");
  });

  it("prevents open redirects", () => {
    expect(safeReturnTo("/admin/products")).toBe("/admin/products");
    expect(safeReturnTo("https://evil.example")).toBe("/");
    expect(safeReturnTo("//evil.example")).toBe("/");
    expect(safeReturnTo("/\\evil")).toBe("/");
    expect(safeReturnTo(null)).toBe("/");
  });

  it("exchanges and validates an authorization code", async () => {
    vi.stubGlobal("fetch", vi.fn(async () => ({
      ok: true,
      json: async () => ({
        access_token: "access", refresh_token: "refresh", id_token: "id-token",
        expires_in: 60, refresh_expires_in: 120, token_type: "Bearer",
      }),
    })));
    const result = await exchangeCode("code", {
      state: "state", nonce: "nonce", codeVerifier: "verifier", returnTo: "/", createdAt: 0,
    }, config);
    expect(result.user).toMatchObject({ subject: "user-1", roles: ["customer"] });
    expect(result.accessToken).toBe("access");
    expect(fetch).toHaveBeenCalledOnce();
  });

  it("rejects token endpoint failures and missing ID tokens", async () => {
    vi.stubGlobal("fetch", vi.fn(async () => ({ ok: false, status: 401 })));
    await expect(exchangeCode("code", {
      state: "state", nonce: "nonce", codeVerifier: "verifier", returnTo: "/", createdAt: 0,
    }, config)).rejects.toThrow(/status 401/);

    vi.stubGlobal("fetch", vi.fn(async () => ({
      ok: true,
      json: async () => ({ access_token: "a", refresh_token: "r", expires_in: 1, refresh_expires_in: 2 }),
    })));
    await expect(exchangeCode("code", {
      state: "state", nonce: "nonce", codeVerifier: "verifier", returnTo: "/", createdAt: 0,
    }, config)).rejects.toThrow(/ID token/);
  });

  it("refreshes tokens and retains the prior ID token when omitted", async () => {
    vi.stubGlobal("fetch", vi.fn(async () => ({
      ok: true,
      json: async () => ({
        access_token: "new-access", refresh_token: "new-refresh",
        expires_in: 60, refresh_expires_in: 120, token_type: "Bearer",
      }),
    })));
    const refreshed = await refreshSession({
      id: "id", accessToken: "old", refreshToken: "refresh", idToken: "old-id",
      accessTokenExpiresAt: 0, refreshTokenExpiresAt: 0, createdAt: 0, lastSeenAt: 0,
      user: { subject: "user", roles: [] },
    }, config);
    expect(refreshed).toMatchObject({ accessToken: "new-access", idToken: "old-id" });
  });

  it("revokes a refresh token and reports logout failure", async () => {
    const session = {
      id: "id", accessToken: "old", refreshToken: "refresh", idToken: "old-id",
      accessTokenExpiresAt: 0, refreshTokenExpiresAt: 0, createdAt: 0, lastSeenAt: 0,
      user: { subject: "user", roles: [] },
    };
    vi.stubGlobal("fetch", vi.fn(async () => ({ ok: true })));
    await expect(revokeSession(session, config)).resolves.toBeUndefined();
    vi.stubGlobal("fetch", vi.fn(async () => ({ ok: false, status: 503 })));
    await expect(revokeSession(session, config)).rejects.toThrow(/status 503/);
  });
});
