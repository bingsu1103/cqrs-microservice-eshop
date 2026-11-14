import { beforeEach, describe, expect, it, vi } from "vitest";
import { NextResponse } from "next/server";

const { get, update, remove, refresh } = vi.hoisted(() => ({
  get: vi.fn(), update: vi.fn(), remove: vi.fn(), refresh: vi.fn(),
}));

vi.mock("./config", () => ({ appConfig: () => ({
  production: true, secureCookies: true, sessionAbsoluteSeconds: 100,
  sessionSecret: "a-secure-development-secret-32-chars",
}) }));
vi.mock("./session", () => ({ sessionManager: () => ({ get, update, delete: remove }) }));
vi.mock("./oidc", () => ({ refreshSession: refresh }));

import { clearSessionCookie, readSession, requireFreshSession, setSessionCookie } from "./request-session";
import { signOpaqueValue } from "./random";

const signedSessionId = signOpaqueValue("session-id", "a-secure-development-secret-32-chars");

function request(cookie?: string) {
  return { cookies: { get: vi.fn(() => cookie ? { value: cookie } : undefined) } } as never;
}

const active = {
  id: "session-id", accessToken: "access", refreshToken: "refresh", idToken: "id",
  accessTokenExpiresAt: Date.now() + 60_000, refreshTokenExpiresAt: Date.now() + 120_000,
  createdAt: Date.now(), lastSeenAt: Date.now(), user: { subject: "user", roles: [] },
};

describe("request sessions", () => {
  beforeEach(() => vi.clearAllMocks());

  it("returns null without a session cookie", async () => {
    expect(await readSession(request())).toBeNull();
    expect(get).not.toHaveBeenCalled();
  });

  it("loads an active session", async () => {
    get.mockResolvedValue(active);
    expect(await requireFreshSession(request(signedSessionId))).toBe(active);
  });

  it("deletes an expired refresh session", async () => {
    get.mockResolvedValue({ ...active, refreshTokenExpiresAt: Date.now() - 1 });
    expect(await requireFreshSession(request(signedSessionId))).toBeNull();
    expect(remove).toHaveBeenCalledWith("session-id");
  });

  it("refreshes an expiring access token", async () => {
    const current = { ...active, accessTokenExpiresAt: Date.now() + 1_000 };
    const next = { ...current, accessToken: "new" };
    get.mockResolvedValue(current);
    refresh.mockResolvedValue(next);
    expect((await requireFreshSession(request(signedSessionId)))?.accessToken).toBe("new");
    expect(update).toHaveBeenCalledWith(next);
  });

  it("removes a session when refresh fails", async () => {
    get.mockResolvedValue({ ...active, accessTokenExpiresAt: Date.now() + 1_000 });
    refresh.mockRejectedValue(new Error("failed"));
    expect(await requireFreshSession(request(signedSessionId))).toBeNull();
    expect(remove).toHaveBeenCalledWith("session-id");
  });

  it("sets and clears a host-only cookie", () => {
    const response = new NextResponse();
    setSessionCookie(response, "session-id");
    expect(response.cookies.get("__Host-eshop-session")?.value).toBe(signedSessionId);
    clearSessionCookie(response);
    expect(response.cookies.get("__Host-eshop-session")?.value).toBe("");
  });
});
