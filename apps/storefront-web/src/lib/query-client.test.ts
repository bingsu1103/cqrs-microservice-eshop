import { describe, expect, it } from "vitest";
import { createQueryClient } from "./query-client";

describe("createQueryClient", () => {
  it("creates isolated clients with storefront cache defaults", () => {
    const first = createQueryClient();
    const second = createQueryClient();
    expect(first).not.toBe(second);
    expect(first.getDefaultOptions().queries?.staleTime).toBe(60_000);
    expect(first.getDefaultOptions().queries?.refetchOnWindowFocus).toBe(false);
    expect(first.getDefaultOptions().mutations?.retry).toBe(false);
  });
});
