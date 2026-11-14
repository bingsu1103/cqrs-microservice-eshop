"use client";

import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { paymentApi, paymentKeys } from "@/api/payment/mutations";
import { formatDateTime, formatMoney } from "@/lib/format";

export function ReconciliationScreen() {
  const [page, setPage] = useState(0);
  const queue = useQuery({ queryKey: paymentKeys.reconciliation(page), queryFn: () => paymentApi.reconciliation(page) });
  return <><header className="admin-page-heading"><div><p>Payments / Reconciliation</p><h1>Queue đối soát</h1><span>Payment pending hoặc refund-pending quá 5 phút; không hỗ trợ mark-success thủ công.</span></div></header><section className="admin-panel admin-products-panel">{queue.isPending ? <div className="skeleton admin-table-skeleton"/> : queue.isError ? <div className="admin-alert danger"><strong>Không thể tải queue đối soát.</strong></div> : queue.data.content.length === 0 ? <div className="admin-empty"><strong>Queue đang sạch.</strong></div> : <div className="admin-table-wrap"><table className="admin-table"><thead><tr><th>Payment</th><th>Order</th><th>Provider</th><th>Số tiền</th><th>Trạng thái</th><th>Cập nhật</th><th/></tr></thead><tbody>{queue.data.content.map((item) => <tr key={item.paymentId}><td><code>{item.paymentId}</code></td><td><code>{item.orderId}</code></td><td>{item.provider}</td><td>{formatMoney(item.amount)}</td><td><span className="admin-status draft">{item.status}</span></td><td>{formatDateTime(item.updatedAt)}</td><td><Link className="admin-row-action" href={`/admin/payments/${item.paymentId}`}>Đối chiếu</Link></td></tr>)}</tbody></table></div>}{queue.data && <nav className="admin-pagination"><button disabled={page === 0} onClick={() => setPage(page - 1)}>← Trước</button><span>Trang {page + 1} / {Math.max(queue.data.totalPages, 1)}</span><button disabled={page + 1 >= queue.data.totalPages} onClick={() => setPage(page + 1)}>Sau →</button></nav>}</section><div className="security-note reconciliation-note"><strong>Nguồn có thẩm quyền</strong><p>Reconciliation job gọi provider và áp dụng state transition phía server. UI chỉ quan sát và mở tra cứu, không sửa trực tiếp trạng thái tài chính.</p></div></>;
}
