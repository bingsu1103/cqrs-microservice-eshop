import { describe, expect, it } from "vitest";
import { canAccessAdminPath, hasAdminCapability, hasAdminRole, normalizeRealmRole } from "@/lib/roles";

describe("realm role normalization", () => {
  it("accepts the lowercase hyphenated roles imported by the local Keycloak realm", () => {
    expect(hasAdminRole(["customer", "catalog-manager"])).toBe(true);
    expect(normalizeRealmRole("ROLE_ORDER_MANAGER")).toBe("ORDER_MANAGER");
  });

  it("does not authorize customer-only sessions", () => {
    expect(hasAdminRole(["customer"])).toBe(false);
  });

  it("limits managers to their operational module", () => {
    expect(hasAdminCapability(["inventory-manager"], "inventory")).toBe(true);
    expect(canAccessAdminPath(["inventory-manager"], "/admin/inventory/adjust")).toBe(true);
    expect(canAccessAdminPath(["inventory-manager"], "/admin/catalog/products")).toBe(false);
    expect(canAccessAdminPath(["order-manager"], "/admin/payments/reconciliation")).toBe(true);
    expect(canAccessAdminPath(["catalog-manager"], "/admin/notifications")).toBe(false);
  });

  it("allows the eshop administrator to access every module", () => {
    expect(canAccessAdminPath(["ROLE_ESHOP_ADMIN"], "/admin/observability")).toBe(true);
  });
});
