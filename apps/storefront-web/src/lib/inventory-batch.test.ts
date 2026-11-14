import { describe, expect, it } from "vitest";
import { chunkSkuIds } from "@/api/inventory/queries";

describe("chunkSkuIds", () => {
  it("bounds every inventory batch request", () => {
    const ids = Array.from({ length: 2_000 }, (_, index) => `sku-${index}`);
    const chunks = chunkSkuIds(ids);

    expect(chunks).toHaveLength(20);
    expect(chunks.every((chunk) => chunk.length <= 100)).toBe(true);
    expect(chunks.flat()).toEqual(ids);
  });
});
