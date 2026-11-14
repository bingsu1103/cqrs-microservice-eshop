"use client";

import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { paymentApi, paymentKeys } from "@/api/payment/mutations";
import { paymentStatusSchema } from "@/api/payment/schemas";
import { formatDateTime, formatMoney } from "@/lib/format";

export function PaymentsScreen() {
  const [input, setInput] = useState("");
  const [search, setSearch] = useState("");
  const [status, setStatus] = useState("");
  const [provider, setProvider] = useState("");
  const [page, setPage] = useState(0);
  const params = { q: search || undefined, status: status || undefined, provider: provider || undefined, page, size: 20 };
  const payments = useQuery({ queryKey: paymentKeys.list(params), queryFn: () => paymentApi.list(params) });
  return <><header className="admin-page-heading"><div><p>Giao dịch / Payments</p><h1>Thanh toán</h1><span>Read model nội bộ; trạng thái provider chỉ thay đổi qua IPN/webhook và reconciliation.</span></div><Link className="button secondary" href="/admin/payments/reconciliation">Queue đối soát</Link></header><section className="admin-panel admin-products-panel"><div className="admin-list-toolbar"><form onSubmit={(event) => { event.preventDefault(); setSearch(input.trim()); setPage(0); }}><input value={input} onChange={(event) => setInput(event.target.value)} placeholder="Payment, order hoặc provider reference…"/><button type="submit">Tìm</button></form><label><span>Provider</span><select value={provider} onChange={(event) => { setProvider(event.target.value); setPage(0); }}><option value="">Tất cả</option><option>VNPAY</option><option>BRAINTREE</option></select></label><label><span>Trạng thái</span><select value={status} onChange={(event) => { setStatus(event.target.value); setPage(0); }}><option value="">Tất cả</option>{paymentStatusSchema.options.map((item) => <option key={item}>{item}</option>)}</select></label></div>{payments.isPending ? <div className="skeleton admin-table-skeleton"/> : payments.isError ? <div className="admin-alert danger"><div><strong>Không thể tải payments</strong><p>{payments.error.message}</p></div><button className="button secondary" onClick={() => void payments.refetch()}>Thử lại</button></div> : payments.data.content.length === 0 ? <div className="admin-empty"><strong>Không có payment phù hợp.</strong></div> : <div className="admin-table-wrap"><table className="admin-table"><thead><tr><th>Payment</th><th>Order</th><th>Provider</th><th>Số tiền</th><th>Trạng thái</th><th>Cập nhật</th><th/></tr></thead><tbody>{payments.data.content.map((item) => <tr key={item.paymentId}><td><code>{item.paymentId.slice(0, 8)}…</code><br/><small>{item.providerTxnRef}</small></td><td><Link className="admin-row-action" href={`/admin/orders/${item.orderId}`}>{item.orderId.slice(0, 8)}…</Link></td><td>{item.provider}</td><td>{formatMoney(item.amount, item.currency)}</td><td><span className={`admin-status ${item.status === "SUCCEEDED" ? "active" : item.status === "FAILED" ? "draft" : "archived"}`}>{item.status}</span></td><td>{formatDateTime(item.updatedAt)}</td><td><Link className="admin-row-action" href={`/admin/payments/${item.paymentId}`}>Chi tiết</Link></td></tr>)}</tbody></table></div>}{payments.data && <nav className="admin-pagination"><span>{payments.data.totalElements} payment</span><button disabled={page === 0} onClick={() => setPage(page - 1)}>← Trước</button><span>Trang {page + 1} / {Math.max(payments.data.totalPages, 1)}</span><button disabled={page + 1 >= payments.data.totalPages} onClick={() => setPage(page + 1)}>Sau →</button></nav>}</section></>;
}
