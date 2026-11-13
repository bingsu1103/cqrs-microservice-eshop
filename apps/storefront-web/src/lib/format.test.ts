import { describe, expect, it } from "vitest";
import { formatDateTime, formatMoney } from "./format";

describe("Vietnamese format helpers", () => {
  it("formats VND without decimal places", () => {
    expect(formatMoney(2_490_000)).toContain("2.490.000");
    expect(formatMoney(2_490_000)).toContain("₫");
  });

  it("formats date time in the configured Vietnam timezone", () => {
    const value = formatDateTime("2026-11-13T14:35:00.000Z");
    expect(value).toContain("13/11/2026");
    expect(value).toContain("21:35");
  });
});
