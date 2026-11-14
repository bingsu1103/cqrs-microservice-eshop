const ADMIN_ROLES = new Set(["ESHOP_ADMIN", "CATALOG_MANAGER", "INVENTORY_MANAGER", "ORDER_MANAGER"]);
export type AdminCapability = "catalog" | "inventory" | "orders" | "system";

const CAPABILITY_ROLES: Record<AdminCapability, Set<string>> = {
  catalog: new Set(["ESHOP_ADMIN", "CATALOG_MANAGER"]),
  inventory: new Set(["ESHOP_ADMIN", "INVENTORY_MANAGER"]),
  orders: new Set(["ESHOP_ADMIN", "ORDER_MANAGER"]),
  system: new Set(["ESHOP_ADMIN"]),
};

export function normalizeRealmRole(role: string): string {
  return role.replace(/^ROLE_/i, "").replaceAll("-", "_").toUpperCase();
}

export function hasAdminRole(roles: string[]): boolean {
  return roles.some((role) => ADMIN_ROLES.has(normalizeRealmRole(role)));
}

export function hasAdminCapability(roles: string[], capability: AdminCapability): boolean {
  return roles.some((role) => CAPABILITY_ROLES[capability].has(normalizeRealmRole(role)));
}

export function requiredAdminCapability(pathname: string): AdminCapability | null {
  if (pathname.startsWith("/admin/catalog")) return "catalog";
  if (pathname.startsWith("/admin/inventory")) return "inventory";
  if (pathname.startsWith("/admin/orders") || pathname.startsWith("/admin/payments")) return "orders";
  if (pathname.startsWith("/admin/notifications") || pathname.startsWith("/admin/observability")) return "system";
  return null;
}

export function canAccessAdminPath(roles: string[], pathname: string): boolean {
  const capability = requiredAdminCapability(pathname);
  return capability ? hasAdminCapability(roles, capability) : hasAdminRole(roles);
}
