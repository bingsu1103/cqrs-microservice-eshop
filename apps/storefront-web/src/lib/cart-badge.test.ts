import { describe, expect, it } from "vitest";
import { cartBadgeCount } from "@/lib/cart-badge";

describe("cart badge count", () => {
  it("uses the current cart total and falls back to zero without cart data", () => {
    expect(cartBadgeCount({ totalQuantity: 7 })).toBe(7);
    expect(cartBadgeCount(undefined)).toBe(0);
  });
});
