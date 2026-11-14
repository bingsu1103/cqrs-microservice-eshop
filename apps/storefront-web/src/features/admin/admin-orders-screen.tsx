"use client";

import { useQuery } from "@tanstack/react-query";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { orderApi, orderKeys, type AdminOrderListParams } from "@/api/order/mutations";
import { orderStatusSchema } from "@/api/order/schemas";
import { OrderStatus } from "@/components/order/order-status";
import { formatDateTime, formatMoney } from "@/lib/format";

export function AdminOrdersScreen() {
  const search = useSearchParams();
  const router = useRouter();
  const rawStatus = search.get("status") ?? "ALL";
  const status = orderStatusSchema.safeParse(rawStatus).success ? rawStatus : "ALL";
  const page = Math.max(0, Number(search.get("page") ?? 0) || 0);
  const q = search.get("q")?.slice(0, 100) || undefined;
  const createdFrom = search.get("createdFrom") || undefined;
  const createdTo = search.get("createdTo") || undefined;
  const params: AdminOrderListParams = { status: status === "ALL" ? undefined : status, q, createdFrom: createdFrom ? `${createdFrom}T00:00:00Z` : undefined, createdTo: createdTo ? `${createdTo}T23:59:59.999Z` : undefined, page, size: 20 };
  const orders = useQuery({ queryKey: orderKeys.adminList(params), queryFn: () => orderApi.adminList(params) });

  function navigate(next: Record<string, string | number | undefined>) {
    const value = new URLSearchParams(search);
    Object.entries(next).forEach(([key, item]) => item === undefined || item === "" ? value.delete(key) : value.set(key, String(item)));
    router.push(`/admin/orders?${value}`);
  }

  return <><header className="admin-page-heading"><div><p>Orders / Operations</p><h1>Đơn hàng</h1><span>Read model trực tiếp từ Order Service; Saga vẫn thay đổi qua command/event.</span></div><Link className="button secondary" href="/admin/orders/projection">Projection tools</Link></header><section className="admin-panel admin-products-panel"><div className="admin-order-filters"><form onSubmit={(event) => { event.preventDefault(); const form = new FormData(event.currentTarget); navigate({ q: String(form.get("q") ?? ""), createdFrom: String(form.get("createdFrom") ?? ""), createdTo: String(form.get("createdTo") ?? ""), page: 0 }); }}><label>Tìm kiếm<input defaultValue={q} name="q" placeholder="Mã đơn, payment ref, customer ID…"/></label><label>Từ ngày<input defaultValue={createdFrom} name="createdFrom" type="date"/></label><label>Đến ngày<input defaultValue={createdTo} name="createdTo" type="date"/></label><button className="button primary" type="submit">Áp dụng</button></form><label>Trạng thái<select value={status} onChange={(event) => navigate({ status: event.target.value === "ALL" ? undefined : event.target.value, page: 0 })}><option value="ALL">Tất cả</option>{orderStatusSchema.options.map((value) => <option key={value}>{value}</option>)}</select></label></div>{orders.isPending ? <div className="skeleton admin-table-skeleton"/> : orders.isError ? <div className="admin-alert danger"><div><strong>Không thể tải đơn hàng</strong><p>{orders.error.message}</p></div><button className="button secondary" onClick={() => void orders.refetch()}>Thử lại</button></div> : orders.data.content.length === 0 ? <div className="admin-empty"><h2>Không có đơn hàng phù hợp</h2><button className="button secondary" onClick={() => router.push("/admin/orders")}>Xóa bộ lọc</button></div> : <div className="admin-table-wrap"><table className="admin-table"><thead><tr><th>Đơn hàng</th><th>Thời gian</th><th>Sản phẩm</th><th>Tổng tiền</th><th>Trạng thái</th><th><span className="sr-only">Tác vụ</span></th></tr></thead><tbody>{orders.data.content.map((order) => <tr key={order.orderId}><td><strong>{order.orderNumber}</strong><br/><small><code>{order.orderId}</code></small></td><td>{formatDateTime(order.createdAt)}</td><td>{order.lines.reduce((sum, line) => sum + line.quantity, 0)}</td><td><strong>{formatMoney(order.totalAmount)}</strong></td><td><OrderStatus status={order.status}/></td><td><Link className="admin-row-action" href={`/admin/orders/${order.orderId}`}>Chi tiết</Link></td></tr>)}</tbody></table></div>}{orders.data && <nav className="admin-pagination"><button disabled={page === 0} onClick={() => navigate({ page: page - 1 })}>← Trước</button><span>Trang {page + 1} / {Math.max(orders.data.totalPages, 1)}</span><button disabled={page + 1 >= orders.data.totalPages} onClick={() => navigate({ page: page + 1 })}>Sau →</button></nav>}</section></>;
}
