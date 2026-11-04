import { describe, expect, it } from "vitest";
import { randomUrlSafe, safeEqual, sha256, signOpaqueValue, verifyOpaqueValue } from "./random";

const secret = "a-secure-development-secret-32-chars";

describe("opaque value signatures", () => {
  it("creates URL-safe high entropy identifiers", () => {
    expect(randomUrlSafe()).toMatch(/^[A-Za-z0-9_-]{40,}$/);
  });

  it("hashes deterministic values", () => {
    expect(sha256("token")).not.toBe("token");
    expect(safeEqual(sha256("token"), sha256("token"))).toBe(true);
    expect(safeEqual(sha256("token"), sha256("other"))).toBe(false);
  });

  it("signs and verifies an opaque identifier", () => {
    const signed = signOpaqueValue("session-id", secret);
    expect(signed).not.toBe("session-id");
    expect(verifyOpaqueValue(signed, secret)).toBe("session-id");
  });

  it("rejects malformed or modified values", () => {
    expect(verifyOpaqueValue("session-id", secret)).toBeNull();
    expect(verifyOpaqueValue(`${signOpaqueValue("session-id", secret)}x`, secret)).toBeNull();
    expect(verifyOpaqueValue(signOpaqueValue("session-id", `${secret}x`), secret)).toBeNull();
  });

  it("compares values without accepting different lengths", () => {
    expect(safeEqual("same", "same")).toBe(true);
    expect(safeEqual("same", "different")).toBe(false);
  });
});
