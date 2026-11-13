"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { AdminGuard } from "@/components/admin/admin-guard";

const groups = [
  ["Vận hành", [["Tổng quan", "/admin"], ["Đơn hàng", "/admin/orders"], ["Payments", "/admin/payments"], ["Refunds", "/admin/refunds"]]],
  ["Catalog", [["Sản phẩm", "/admin/catalog/products"], ["Brand", "/admin/catalog/brands"], ["Category", "/admin/catalog/categories"], ["Projection", "/admin/catalog/projection"]]],
  ["Kho hàng", [["Inventory", "/admin/inventory"], ["Reservations", "/admin/inventory/reservations"]]],
  ["Hệ thống", [["Notifications", "/admin/notifications"], ["Observability", "/admin/observability"]]],
] as const;

export function AdminShell({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  return <AdminGuard><div className="admin-app"><aside className="admin-sidebar"><Link className="admin-brand" href="/admin"><span>TE</span><div><strong>Technology Eshop</strong><small>Back-office</small></div></Link><div className="environment-badge">● DEV</div><nav>{groups.map(([group, items]) => <div className="admin-nav-group" key={group}><span>{group}</span>{items.map(([label, href]) => <Link className={pathname === href || (href !== "/admin" && pathname.startsWith(href)) ? "active" : ""} href={href} key={href}>{label}</Link>)}</div>)}</nav><div className="admin-user"><span>MA</span><div><strong>Minh Anh</strong><small>Vai trò vận hành</small></div></div></aside><div className="admin-main"><header className="admin-topbar"><div><span>Back-office</span><strong>Technology Eshop</strong></div><div><Link href="/">Mở storefront ↗</Link><button aria-label="Thông báo" type="button">♢</button></div></header><main className="admin-content">{children}</main></div></div></AdminGuard>;
}
