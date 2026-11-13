const ADMIN_ROLES = new Set(["ESHOP_ADMIN", "CATALOG_MANAGER", "INVENTORY_MANAGER", "ORDER_MANAGER"]);

export function normalizeRealmRole(role: string): string {
  return role.replace(/^ROLE_/i, "").replaceAll("-", "_").toUpperCase();
}

export function hasAdminRole(roles: string[]): boolean {
  return roles.some((role) => ADMIN_ROLES.has(normalizeRealmRole(role)));
}
