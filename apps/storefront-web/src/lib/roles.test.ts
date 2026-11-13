import { describe, expect, it } from "vitest";
import { hasAdminRole, normalizeRealmRole } from "@/lib/roles";

describe("realm role normalization", () => {
  it("accepts the lowercase hyphenated roles imported by the local Keycloak realm", () => {
    expect(hasAdminRole(["customer", "catalog-manager"])).toBe(true);
    expect(normalizeRealmRole("ROLE_ORDER_MANAGER")).toBe("ORDER_MANAGER");
  });

  it("does not authorize customer-only sessions", () => {
    expect(hasAdminRole(["customer"])).toBe(false);
  });
});
