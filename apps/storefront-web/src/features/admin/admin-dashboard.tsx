"use client";

import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import { catalogApi, catalogKeys } from "@/api/catalog/queries";
import { inventoryApi, inventoryKeys } from "@/api/inventory/queries";
import { notificationApi, notificationKeys } from "@/api/notification/queries";
import { orderApi, orderKeys } from "@/api/order/mutations";
import { formatDateTime, formatMoney } from "@/lib/format";

export function AdminDashboard() {
  const active = useQuery({ queryKey: catalogKeys.adminProducts({ status: "ACTIVE", size: 5 }), queryFn: () => catalogApi.adminListProducts({ status: "ACTIVE", size: 5 }) });
  const draft = useQuery({ queryKey: catalogKeys.adminProducts({ status: "DRAFT", size: 1 }), queryFn: () => catalogApi.adminListProducts({ status: "DRAFT", size: 1 }) });
  const lowStockParams = { lowStock: true, threshold: 10, page: 0, size: 1 };
  const lowStock = useQuery({ queryKey: inventoryKeys.adminList(lowStockParams), queryFn: () => inventoryApi.adminList(lowStockParams) });
  const pendingParams = { status: "PAYMENT_PENDING", page: 0, size: 1 };
  const pendingOrders = useQuery({ queryKey: orderKeys.adminList(pendingParams), queryFn: () => orderApi.adminList(pendingParams) });
  const notifications = useQuery({ queryKey: notificationKeys.stats(), queryFn: notificationApi.stats });
  const queries = [active, draft, lowStock, pendingOrders, notifications];
  const unavailable = queries.some((query) => query.isError);

  return <><header className="admin-page-heading"><div><p>Tổng quan / Hôm nay</p><h1>Trung tâm vận hành</h1><span>Dữ liệu trực tiếp từ các service đã kết nối.</span></div><span className={unavailable ? "data-health down" : "data-health"}>{unavailable ? "● Dữ liệu gián đoạn" : "● Đang đồng bộ"}</span></header><section className="admin-kpis"><article><span>Active products</span><strong>{active.data?.totalElements ?? "—"}</strong><Link href="/admin/catalog/products?status=ACTIVE">Xem catalog →</Link></article><article><span>Draft products</span><strong>{draft.data?.totalElements ?? "—"}</strong><Link href="/admin/catalog/products?status=DRAFT">Cần hoàn thiện →</Link></article><article><span>Low-stock SKUs</span><strong>{lowStock.data?.totalElements ?? "—"}</strong><Link href="/admin/inventory">Xem tồn kho →</Link></article><article><span>Pending payments</span><strong>{pendingOrders.data?.totalElements ?? "—"}</strong><Link href="/admin/orders?status=PAYMENT_PENDING">Xem đơn hàng →</Link></article><article><span>Dead notifications</span><strong>{notifications.data?.dead ?? "—"}</strong><Link href="/admin/notifications?status=DEAD">Điều tra →</Link></article></section>{unavailable && <div className="admin-alert danger"><div><strong>Một hoặc nhiều service không phản hồi</strong><p>Các KPI còn lại vẫn dùng dữ liệu từ service đang khả dụng.</p></div><button className="button secondary" onClick={() => { for (const query of queries) void query.refetch(); }}>Thử lại</button></div>}<div className="admin-dashboard-grid"><section className="admin-panel"><div className="admin-panel-heading"><div><h2>Sản phẩm cập nhật gần đây</h2><p>Nguồn: Catalog read model</p></div><Link href="/admin/catalog/products">Xem tất cả</Link></div>{active.isPending ? <div className="skeleton admin-table-skeleton"/> : active.data?.items.length ? <div className="compact-products">{active.data.items.map((product) => <div key={product.productId}><span className="admin-product-thumb">TECH</span><div><strong>{product.name}</strong><small>{product.slug} · {formatDateTime(product.updatedAt)}</small></div><strong>{formatMoney(product.minPrice)}</strong><span className="admin-status active">ACTIVE</span></div>)}</div> : <p className="admin-empty">Chưa có sản phẩm active.</p>}</section><section className="admin-panel"><div className="admin-panel-heading"><div><h2>Trạng thái dịch vụ</h2><p>Nguồn: operations aggregate</p></div><Link href="/admin/observability">Mở quan sát</Link></div><div className="service-health">{[active, lowStock, pendingOrders, notifications].map((query, index) => { const service = ["Catalog", "Inventory", "Order", "Notification"][index]; return <div key={service}><strong>{service}</strong><span>{query.isError ? "Không phản hồi" : query.isPending ? "Đang kiểm tra" : "API sẵn sàng"}</span><b>{query.isError ? "DOWN" : query.isPending ? "CHECKING" : "UP"}</b></div>; })}</div></section></div></>;
}
