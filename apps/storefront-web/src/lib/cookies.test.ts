import { describe, expect, it } from "vitest";
import { oauthCookieName, secureCookieOptions, sessionCookieName } from "./cookies";

describe("secure cookies", () => {
  it("uses __Host prefix and Secure in production", () => {
    expect(sessionCookieName(true)).toBe("__Host-eshop-session");
    expect(oauthCookieName(true)).toBe("__Host-eshop-oauth");
    expect(secureCookieOptions(true, 60)).toMatchObject({
      httpOnly: true, secure: true, sameSite: "lax", path: "/", maxAge: 60,
    });
  });
  it("allows HTTP-only local development", () => {
    expect(sessionCookieName(false)).toBe("eshop-session");
    expect(secureCookieOptions(false, 60).secure).toBe(false);
  });
});
