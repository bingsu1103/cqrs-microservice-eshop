"use client";

import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import { authApi, authKeys } from "@/api/auth/queries";
import { catalogApi, catalogKeys } from "@/api/catalog/queries";
import { inventoryApi, inventoryKeys } from "@/api/inventory/queries";
import { notificationApi, notificationKeys } from "@/api/notification/queries";
import { orderApi, orderKeys } from "@/api/order/mutations";
import { formatDateTime, formatMoney } from "@/lib/format";
import { hasAdminCapability } from "@/lib/roles";

export function AdminDashboard() {
  const session = useQuery({ queryKey: authKeys.session, queryFn: authApi.session, staleTime: 30_000 });
  const roles = session.data?.authenticated ? session.data.user.roles : [];
  const canCatalog = hasAdminCapability(roles, "catalog");
  const canInventory = hasAdminCapability(roles, "inventory");
  const canOrders = hasAdminCapability(roles, "orders");
  const canSystem = hasAdminCapability(roles, "system");

  const activeParams = { status: "ACTIVE" as const, size: 5 };
  const draftParams = { status: "DRAFT" as const, size: 1 };
  const active = useQuery({ queryKey: catalogKeys.adminProducts(activeParams), queryFn: () => catalogApi.adminListProducts(activeParams), enabled: canCatalog });
  const draft = useQuery({ queryKey: catalogKeys.adminProducts(draftParams), queryFn: () => catalogApi.adminListProducts(draftParams), enabled: canCatalog });
  const lowStockParams = { lowStock: true, threshold: 10, page: 0, size: 1 };
  const lowStock = useQuery({ queryKey: inventoryKeys.adminList(lowStockParams), queryFn: () => inventoryApi.adminList(lowStockParams), enabled: canInventory });
  const pendingParams = { status: "PAYMENT_PENDING", page: 0, size: 1 };
  const pendingOrders = useQuery({ queryKey: orderKeys.adminList(pendingParams), queryFn: () => orderApi.adminList(pendingParams), enabled: canOrders });
  const notifications = useQuery({ queryKey: notificationKeys.stats(), queryFn: notificationApi.stats, enabled: canSystem });
  const availableQueries = [
    ...(canCatalog ? [active, draft] : []),
    ...(canInventory ? [lowStock] : []),
    ...(canOrders ? [pendingOrders] : []),
    ...(canSystem ? [notifications] : []),
  ];
  const unavailable = availableQueries.some((query) => query.isError);
  const serviceRows = [
    ...(canCatalog ? [{ name: "Catalog", query: active }] : []),
    ...(canInventory ? [{ name: "Inventory", query: lowStock }] : []),
    ...(canOrders ? [{ name: "Order & Payment", query: pendingOrders }] : []),
    ...(canSystem ? [{ name: "Notification", query: notifications }] : []),
  ];

  return <>
    <header className="admin-page-heading"><div><p>Tổng quan / Hôm nay</p><h1>Trung tâm vận hành</h1><span>Chỉ hiển thị dữ liệu thuộc phạm vi vai trò hiện tại.</span></div><span className={unavailable ? "data-health down" : "data-health"}>{unavailable ? "● Dữ liệu gián đoạn" : "● Đang đồng bộ"}</span></header>
    <section className="admin-kpis">
      {canCatalog && <><article><span>Active products</span><strong>{active.data?.totalElements ?? "—"}</strong><Link href="/admin/catalog/products?status=ACTIVE">Xem catalog →</Link></article><article><span>Draft products</span><strong>{draft.data?.totalElements ?? "—"}</strong><Link href="/admin/catalog/products?status=DRAFT">Cần hoàn thiện →</Link></article></>}
      {canInventory && <article><span>Low-stock SKUs</span><strong>{lowStock.data?.totalElements ?? "—"}</strong><Link href="/admin/inventory">Xem tồn kho →</Link></article>}
      {canOrders && <article><span>Pending payments</span><strong>{pendingOrders.data?.totalElements ?? "—"}</strong><Link href="/admin/orders?status=PAYMENT_PENDING">Xem đơn hàng →</Link></article>}
      {canSystem && <article><span>Dead notifications</span><strong>{notifications.data?.dead ?? "—"}</strong><Link href="/admin/notifications?status=DEAD">Điều tra →</Link></article>}
    </section>
    {unavailable && <div className="admin-alert danger"><div><strong>Một hoặc nhiều service trong phạm vi quyền không phản hồi</strong><p>Các KPI còn lại vẫn dùng dữ liệu từ service đang khả dụng.</p></div><button className="button secondary" onClick={() => { for (const query of availableQueries) void query.refetch(); }}>Thử lại</button></div>}
    <div className="admin-dashboard-grid">
      {canCatalog && <section className="admin-panel"><div className="admin-panel-heading"><div><h2>Sản phẩm cập nhật gần đây</h2><p>Nguồn: Catalog read model</p></div><Link href="/admin/catalog/products">Xem tất cả</Link></div>{active.isPending ? <div className="skeleton admin-table-skeleton"/> : active.data?.items.length ? <div className="compact-products">{active.data.items.map((product) => <div key={product.productId}><span className="admin-product-thumb">TECH</span><div><strong>{product.name}</strong><small>{product.slug} · {formatDateTime(product.updatedAt)}</small></div><strong>{formatMoney(product.minPrice)}</strong><span className="admin-status active">ACTIVE</span></div>)}</div> : <p className="admin-empty">Chưa có sản phẩm active.</p>}</section>}
      <section className="admin-panel"><div className="admin-panel-heading"><div><h2>Trạng thái API được cấp quyền</h2><p>Không gọi API ngoài phạm vi vai trò</p></div>{canSystem && <Link href="/admin/observability">Mở quan sát</Link>}</div><div className="service-health">{serviceRows.map(({ name, query }) => <div key={name}><strong>{name}</strong><span>{query.isError ? "Không phản hồi" : query.isPending ? "Đang kiểm tra" : "API sẵn sàng"}</span><b>{query.isError ? "DOWN" : query.isPending ? "CHECKING" : "UP"}</b></div>)}</div></section>
    </div>
  </>;
}
