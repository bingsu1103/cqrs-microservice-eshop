"use client";

import { useMutation } from "@tanstack/react-query";
import { useState } from "react";
import { orderApi } from "@/api/order/mutations";

export function OrderProjectionScreen() {
  const [reason, setReason] = useState("");
  const [confirmation, setConfirmation] = useState("");
  const rebuild = useMutation({ mutationFn: orderApi.rebuildProjection });
  return <><header className="admin-page-heading"><div><p>Orders / Projection & Recovery</p><h1>Order projection</h1><span>Rebuild Mongo read model từ event source; không sửa lịch sử đơn hàng.</span></div></header><div className="projection-grid"><section className="admin-form-card"><h2>Phạm vi recovery</h2><div className="projection-note"><strong>Event source được giữ nguyên</strong><p>Chỉ order read model MongoDB được dựng lại từ Axon/PostgreSQL event source.</p></div><p>Dùng khi query model sai lệch hoặc cần phục hồi sau incident. Theo dõi service health và log tập trung trong Observability.</p></section><section className="admin-form-card destructive-card"><h2>Rebuild order projection</h2><label>Lý do<textarea rows={4} value={reason} onChange={(event) => setReason(event.target.value)} /></label><label>Nhập <code>REBUILD ORDERS</code><input value={confirmation} onChange={(event) => setConfirmation(event.target.value)} /></label><button className="button primary" disabled={reason.trim().length < 5 || confirmation !== "REBUILD ORDERS" || rebuild.isPending} onClick={() => rebuild.mutate()}>{rebuild.isPending ? "Đang replay…" : "Rebuild orders"}</button>{rebuild.isSuccess && <div className="admin-alert success"><strong>Hoàn tất: {rebuild.data.orders} orders · {rebuild.data.replayedEvents} events</strong></div>}{rebuild.isError && <div className="admin-alert danger"><strong>{rebuild.error.message}</strong></div>}</section></div></>;
}
