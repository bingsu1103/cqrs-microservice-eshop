"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import Link from "next/link";
import { useState } from "react";
import { orderApi, orderKeys } from "@/api/order/mutations";
import { OrderStatus } from "@/components/order/order-status";
import { formatDateTime, formatMoney } from "@/lib/format";

const cancellable = new Set(["PENDING", "STOCK_RESERVED", "PAYMENT_PENDING", "PAYMENT_FAILED"]);

export function AdminOrderDetailScreen({ orderId }: { orderId: string }) {
  const client = useQueryClient();
  const [reason, setReason] = useState("");
  const order = useQuery({ queryKey: orderKeys.adminDetail(orderId), queryFn: () => orderApi.adminDetail(orderId) });
  const forceCancel = useMutation({ mutationFn: () => orderApi.forceCancel(orderId, reason.trim()), onSuccess: () => { setReason(""); void client.invalidateQueries({ queryKey: orderKeys.adminDetail(orderId) }); } });
  if (order.isPending) return <div className="skeleton admin-table-skeleton"/>;
  if (order.isError) return <div className="admin-alert danger"><div><strong>Không thể tải đơn hàng</strong><p>{order.error.message}</p></div><Link className="button secondary" href="/admin/orders">Về danh sách</Link></div>;
  const data = order.data;
  return <><header className="admin-page-heading"><div><p><Link href="/admin/orders">Orders</Link> / {data.orderNumber}</p><h1>{data.orderNumber}</h1><span><code>{data.orderId}</code> · cập nhật {formatDateTime(data.updatedAt)}</span></div><OrderStatus status={data.status}/></header>{data.status === "PAYMENT_RECOVERY_REQUIRED" && <div className="admin-alert danger"><div><strong>Cần đối soát payment trước khi xử lý</strong><p>Không force-cancel hoặc yêu cầu khách thanh toán lại khi chưa xác minh provider.</p></div><Link className="button secondary" href="/admin/payments/lookup">Mở payment lookup</Link></div>}<div className="admin-order-detail-grid"><section className="admin-form-card"><h2>Thông tin đơn</h2><dl className="payment-result"><div><dt>Ngày tạo</dt><dd>{formatDateTime(data.createdAt)}</dd></div><div><dt>Phiên bản</dt><dd>{data.version}</dd></div><div><dt>Payment reference</dt><dd><code>{data.paymentReference ?? "Chưa có"}</code></dd></div><div><dt>Đã hoàn</dt><dd>{formatMoney(data.refundedAmount)}</dd></div><div><dt>Lỗi gần nhất</dt><dd>{data.failureReason ?? "—"}</dd></div><div><dt>Lý do hủy</dt><dd>{data.cancellationReason ?? "—"}</dd></div></dl><h2>Sản phẩm</h2>{data.lines.map((line) => <div className="admin-order-line" key={line.skuId}><div><strong>{line.productName}</strong><small>{line.skuCode} · {Object.values(line.optionValues).join(" · ")}</small></div><span>{line.quantity} × {formatMoney(line.unitPrice)}</span><strong>{formatMoney(line.quantity * line.unitPrice)}</strong></div>)}</section><aside className="admin-form-card"><h2>Thanh toán & giao hàng</h2><dl className="payment-result"><div><dt>Tạm tính</dt><dd>{formatMoney(data.subtotalAmount)}</dd></div><div><dt>Phí giao hàng</dt><dd>{formatMoney(data.shippingFee)}</dd></div><div><dt>Giảm giá</dt><dd>−{formatMoney(data.discountAmount)}</dd></div><div><dt>Tổng cộng</dt><dd>{formatMoney(data.totalAmount)}</dd></div></dl><address><strong>{data.shippingAddress.recipientName}</strong><br/>{data.shippingAddress.phone}<br/>{data.shippingAddress.line1}{data.shippingAddress.line2 && <><br/>{data.shippingAddress.line2}</>}<br/>{data.shippingAddress.ward}, {data.shippingAddress.district}, {data.shippingAddress.province}</address>{cancellable.has(data.status) && <div className="manual-release"><strong>Force cancel có kiểm toán</strong><p>Chỉ dùng để recovery; command vẫn đi qua aggregate và compensation workflow.</p><label>Lý do<textarea rows={3} value={reason} onChange={(event) => setReason(event.target.value)} maxLength={500}/></label><button className="button danger" disabled={reason.trim().length < 3 || forceCancel.isPending} onClick={() => window.confirm("Xác nhận force-cancel đơn hàng?") && forceCancel.mutate()}>{forceCancel.isPending ? "Đang gửi…" : "Force cancel"}</button>{forceCancel.isError && <p className="inline-error">{forceCancel.error.message}</p>}</div>}</aside></div></>;
}
