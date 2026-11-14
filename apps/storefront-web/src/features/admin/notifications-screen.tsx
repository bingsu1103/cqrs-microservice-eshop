"use client";

import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { notificationApi, notificationKeys } from "@/api/notification/queries";
import { deliveryStatusSchema } from "@/api/notification/schemas";
import { formatDateTime } from "@/lib/format";

export function NotificationsScreen() {
  const [input, setInput] = useState("");
  const [search, setSearch] = useState("");
  const [status, setStatus] = useState("");
  const [page, setPage] = useState(0);
  const params = { q: search || undefined, status: status || undefined, page, size: 20 };
  const list = useQuery({ queryKey: notificationKeys.list(params), queryFn: () => notificationApi.list(params) });
  const stats = useQuery({ queryKey: notificationKeys.stats(), queryFn: notificationApi.stats });
  return <><header className="admin-page-heading"><div><p>Operations / Notifications</p><h1>Email deliveries</h1><span>Metadata đã redacted; nội dung email không được trả về admin API.</span></div></header><div className="payment-kpis"><div><span>Đang chờ</span><strong>{stats.data?.pending ?? "—"}</strong><small>PENDING</small></div><div><span>Đã gửi 24h</span><strong>{stats.data?.sentLast24Hours ?? "—"}</strong><small>SENT</small></div><div><span>Dead-letter</span><strong>{stats.data?.dead ?? "—"}</strong><small>Cần điều tra</small></div></div><section className="admin-panel admin-products-panel"><div className="admin-list-toolbar"><form onSubmit={(event) => { event.preventDefault(); setSearch(input.trim()); setPage(0); }}><input value={input} onChange={(event) => setInput(event.target.value)} placeholder="Email, event type hoặc subject…"/><button type="submit">Tìm</button></form><label><span>Trạng thái</span><select value={status} onChange={(event) => { setStatus(event.target.value); setPage(0); }}><option value="">Tất cả</option>{deliveryStatusSchema.options.map((item) => <option key={item}>{item}</option>)}</select></label></div>{list.isPending ? <div className="skeleton admin-table-skeleton"/> : list.isError ? <div className="admin-alert danger"><strong>Không thể tải notification deliveries.</strong></div> : list.data.content.length === 0 ? <div className="admin-empty"><strong>Không có delivery phù hợp.</strong></div> : <div className="admin-table-wrap"><table className="admin-table"><thead><tr><th>Delivery</th><th>Event</th><th>Người nhận</th><th>Template</th><th>Trạng thái</th><th>Attempts</th><th>Thời gian</th><th/></tr></thead><tbody>{list.data.content.map((item) => <tr key={item.deliveryId}><td><code>{item.deliveryId.slice(0, 8)}…</code></td><td>{item.eventType}</td><td>{item.recipientEmail}</td><td>{item.templateKey}@{item.templateVersion}</td><td><span className={`admin-status ${item.status === "SENT" ? "active" : item.status === "DEAD" ? "draft" : "archived"}`}>{item.status}</span></td><td>{item.attempts}</td><td>{formatDateTime(item.sentAt ?? item.nextAttemptAt)}</td><td><Link className="admin-row-action" href={`/admin/notifications/${item.deliveryId}`}>Chi tiết</Link></td></tr>)}</tbody></table></div>}{list.data && <nav className="admin-pagination"><span>{list.data.totalElements} delivery</span><button disabled={page === 0} onClick={() => setPage(page - 1)}>← Trước</button><span>Trang {page + 1} / {Math.max(list.data.totalPages, 1)}</span><button disabled={page + 1 >= list.data.totalPages} onClick={() => setPage(page + 1)}>Sau →</button></nav>}</section></>;
}
