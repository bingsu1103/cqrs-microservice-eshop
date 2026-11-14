"use client";

import Link from "next/link";
import { useMutation, useQuery } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { cartApi, cartKeys } from "@/api/cart/mutations";
import { orderApi } from "@/api/order/mutations";
import { useCheckout } from "@/features/checkout/checkout-provider";
import { CheckoutSteps } from "@/features/checkout/checkout-steps";
import { formatMoney } from "@/lib/format";
import { checkoutPaymentMethods } from "@/lib/payment-methods";

export function PaymentReviewScreen() {
  const checkout = useCheckout();
  const router = useRouter();
  const [accepted, setAccepted] = useState(false);
  const cart = useQuery({ queryKey: cartKeys.current(), queryFn: cartApi.current });
  const order = useMutation({
    mutationFn: () => orderApi.create(checkout.address!),
    onSuccess: (result) => router.push(`/don-hang/${result.orderId}/dang-xu-ly`),
  });

  if (!checkout.ready) return <div className="checkout-page container"><div className="skeleton cart-summary-skeleton" /></div>;
  if (!checkout.address) return <section className="checkout-page container"><CheckoutSteps current={2} /><div className="cart-gate"><h1>Chưa có địa chỉ giao hàng</h1><p>Vui lòng hoàn tất bước giao hàng trước khi tạo đơn.</p><Link className="button primary" href="/checkout/giao-hang">Nhập địa chỉ</Link></div></section>;

  return <div className="checkout-page container">
    <CheckoutSteps current={2} />
    <div className="checkout-title"><p className="eyebrow">Bước 3</p><h1>Kiểm tra và thanh toán</h1><p>Xác nhận thông tin lần cuối trước khi tạo đơn.</p></div>
    <div className="checkout-review-layout">
      <section className="review-stack">
        <article className="form-card">
          <div className="review-section-heading"><h2>Giao đến</h2><Link href="/checkout/giao-hang">Chỉnh sửa</Link></div>
          <address><strong>{checkout.address.recipientName}</strong><br />{checkout.address.phone}<br />{checkout.address.line1}{checkout.address.line2 && `, ${checkout.address.line2}`}<br />{checkout.address.ward}, {checkout.address.district}, {checkout.address.province}</address>
        </article>
        <article className="form-card">
          <h2>Phương thức thanh toán</h2>
          {checkoutPaymentMethods.map((method) => <div className="payment-method selected" key={method.provider}><input type="radio" checked readOnly aria-label={method.label} /><span><strong>{method.label}</strong><small>{method.description}</small></span><b>Sandbox</b></div>)}
        </article>
      </section>
      <aside className="cart-summary">
        <h2>Đơn hàng</h2>
        {cart.data?.items.map((item) => <div className="summary-item" key={item.skuId}><span>{item.productName} × {item.quantity}</span><strong>{formatMoney(item.lineTotal)}</strong></div>)}
        <dl><div><dt>Tạm tính</dt><dd>{cart.data ? formatMoney(cart.data.subtotalAmount) : "—"}</dd></div><div><dt>Phí giao hàng</dt><dd>0 ₫</dd></div><div className="cart-total"><dt>Tổng cộng</dt><dd>{cart.data ? formatMoney(cart.data.subtotalAmount) : "—"}</dd></div></dl>
        <label className="terms"><input type="checkbox" checked={accepted} onChange={(event) => setAccepted(event.target.checked)} /> Tôi đồng ý với Điều khoản mua hàng.</label>
        <button className="button primary checkout-button" disabled={!accepted || !cart.data || order.isPending} onClick={() => order.mutate()}>{order.isPending ? "Đang tạo đơn…" : `Đặt hàng${cart.data ? ` • ${formatMoney(cart.data.subtotalAmount)}` : ""}`}</button>
        {order.isError && <p className="inline-error">Không thể tạo đơn. Yêu cầu an toàn để thử lại mà không tạo đơn trùng.</p>}
        <p>Hàng sẽ được giữ có thời hạn sau khi đơn được tạo.</p>
      </aside>
    </div>
  </div>;
}
