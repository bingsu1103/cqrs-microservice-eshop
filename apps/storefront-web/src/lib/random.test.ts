import { describe, expect, it } from "vitest";
import { randomUrlSafe, safeEqual, sha256 } from "./random";

describe("random helpers", () => {
  it("creates URL-safe high entropy identifiers", () => {
    expect(randomUrlSafe()).toMatch(/^[A-Za-z0-9_-]{40,}$/);
  });
  it("hashes and compares without plain-text equality", () => {
    expect(sha256("token")).not.toBe("token");
    expect(safeEqual(sha256("token"), sha256("token"))).toBe(true);
    expect(safeEqual(sha256("token"), sha256("other"))).toBe(false);
    expect(safeEqual("a", "longer")).toBe(false);
  });
});
