"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation } from "@tanstack/react-query";
import { useRef, useState } from "react";
import { useForm, useWatch } from "react-hook-form";
import { paymentApi } from "@/api/payment/mutations";
import { refundRequestSchema, type RefundRequest } from "@/api/payment/schemas";
import { formatMoney } from "@/lib/format";

export function RefundScreen({ paymentId }: { paymentId: string }) {
  const key = useRef(crypto.randomUUID());
  const [confirmed, setConfirmed] = useState(false);
  const form = useForm<RefundRequest>({ resolver: zodResolver(refundRequestSchema), defaultValues: { amount: 0, reason: "" } });
  const values = useWatch({ control: form.control });
  const refund = useMutation({ mutationFn: (request: RefundRequest) => paymentApi.refund(paymentId, request, key.current), onSuccess: () => { key.current = crypto.randomUUID(); setConfirmed(false); } });
  const amount = values.amount ?? 0;
  const reason = values.reason ?? "";

  return <>
    <header className="admin-page-heading"><div><p>Payments / Refund</p><h1>Hoàn tiền</h1><span>Payment: <code>{paymentId}</code></span></div></header>
    <div className="projection-grid">
      <form className="admin-form-card refund-form" onSubmit={form.handleSubmit(() => setConfirmed(true))}>
        <div className="integration-banner"><strong>Thiếu payment/refund read model</strong><p>Chưa thể xác minh số tiền còn được hoàn hoặc hiển thị lịch sử. Chỉ tiếp tục khi số tiền đã được đối chiếu từ nguồn có thẩm quyền.</p></div>
        <label>Số tiền hoàn (VND)<input type="number" min="1" step="1" {...form.register("amount", { valueAsNumber: true })}/><small>{amount > 0 ? formatMoney(amount) : "Nhập số nguyên dương"}</small>{form.formState.errors.amount && <em>{form.formState.errors.amount.message}</em>}</label>
        <label>Lý do<textarea rows={4} maxLength={255} {...form.register("reason")} placeholder="Lý do nghiệp vụ đã được xác minh"/>{form.formState.errors.reason && <em>{form.formState.errors.reason.message}</em>}</label>
        <div className="security-note"><strong>Trước khi gửi</strong><p>Không nhập PAN/CVV hoặc secret. Một idempotency key ổn định được giữ cho đến khi request có kết quả.</p></div>
        <button className="button primary" disabled={refund.isPending}>Kiểm tra và xác nhận</button>
        {refund.isError && <p className="inline-error">{refund.error.message}</p>}
      </form>
      <section className="admin-form-card"><h2>Kết quả lệnh hoàn tiền</h2>{refund.data ? <dl className="payment-result"><div><dt>Refund ID</dt><dd><code>{refund.data.refundId}</code></dd></div><div><dt>Trạng thái</dt><dd>{refund.data.status}</dd></div><div><dt>Số tiền</dt><dd>{formatMoney(refund.data.amount)}</dd></div><div><dt>Provider refund</dt><dd>{refund.data.providerRefundId ?? "Chưa có"}</dd></div></dl> : <div className="admin-empty">Chưa gửi lệnh hoàn tiền.</div>}</section>
    </div>
    {confirmed && <div className="admin-modal-backdrop" role="presentation"><section className="refund-confirm" role="dialog" aria-modal="true" aria-labelledby="refund-title"><h2 id="refund-title">Xác nhận hoàn tiền</h2><p>Gửi yêu cầu hoàn <strong>{formatMoney(amount)}</strong> cho payment <code>{paymentId}</code>?</p><blockquote>{reason}</blockquote><div><button className="button" onClick={() => setConfirmed(false)}>Quay lại</button><button className="button danger" disabled={refund.isPending} onClick={() => refund.mutate({ amount, reason })}>Xác nhận gửi</button></div></section></div>}
  </>;
}
