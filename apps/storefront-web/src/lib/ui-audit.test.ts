import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { describe, expect, it } from "vitest";

const source = (relativePath: string) => readFileSync(resolve(process.cwd(), relativePath), "utf8");

describe("frontend audit", () => {
  it("does not render controls or table values for unsupported features", () => {
    const combined = [
      "src/features/checkout/shipping-screen.tsx",
      "src/features/admin/admin-products-screen.tsx",
      "src/features/admin/taxonomy-management-screen.tsx",
      "src/features/admin/catalog-projection-screen.tsx",
      "src/features/admin/order-projection-screen.tsx",
    ].map(source).join("\n");

    expect(combined).not.toContain("Sắp ra mắt");
    expect(combined).not.toContain("Chưa có API");
    expect(combined).not.toContain("Chưa có status API");
    expect(combined).not.toContain("Chưa có history API");
    expect(combined).not.toContain("Chờ observability");
    expect(combined).not.toContain('aria-label="Chọn tất cả"');
  });
});
