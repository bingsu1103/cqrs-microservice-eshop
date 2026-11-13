"use client";

import { useQuery } from "@tanstack/react-query";
import Link from "next/link";
import { z } from "zod";
import { orderApi, orderKeys } from "@/api/order/mutations";
import { OrderStatus } from "@/components/order/order-status";

type ResultMode = "provider-return" | "result" | "success";
const finalStatuses = new Set(["CONFIRMED", "PAYMENT_FAILED", "CANCELLED", "REFUNDED", "PAYMENT_RECOVERY_REQUIRED"]);

export function PaymentResultScreen({ orderId, mode }: { orderId?: string; mode: ResultMode }) {
  const validOrderId = z.string().uuid().safeParse(orderId).success;
  const order = useQuery({
    queryKey: orderKeys.detail(orderId ?? "missing"),
    queryFn: () => orderApi.detail(orderId!),
    enabled: validOrderId,
    refetchInterval: (query) => query.state.data && finalStatuses.has(query.state.data.status) ? false : 2_500,
  });

  if (!validOrderId) return <ResultFrame tone="pending" eyebrow={mode === "provider-return" ? "VNPay return" : "Kết quả thanh toán"} title="Đang chờ xác minh phía server" description="Trang quay về từ trình duyệt không phải bằng chứng thanh toán. Thiếu orderId hợp lệ nên hệ thống chưa thể đọc trạng thái có thẩm quyền."/>;
  if (order.isPending) return <ResultFrame tone="pending" eyebrow="Đang đồng bộ" title="Đang xác minh thanh toán" description="Hệ thống đang chờ IPN/webhook và trạng thái đơn hàng từ server." busy/>;
  if (order.isError) return <ResultFrame tone="danger" eyebrow="Chưa thể kiểm tra" title="Không đọc được trạng thái đơn" description="Không thanh toán lại lúc này. Hãy thử kiểm tra lại hoặc mở chi tiết đơn hàng." action={<button className="button primary" onClick={() => void order.refetch()}>Kiểm tra lại</button>}/>;

  const status = order.data.status;
  const succeeded = status === "PAID" || status === "CONFIRMED";
  const failed = status === "PAYMENT_FAILED" || status === "CANCELLED";
  const recovery = status === "PAYMENT_RECOVERY_REQUIRED";
  const title = succeeded ? (status === "CONFIRMED" ? "Đặt hàng thành công" : "Đã nhận thanh toán") : failed ? "Thanh toán chưa thành công" : recovery ? "Cần xác minh thanh toán" : "Đang chờ xác nhận thanh toán";
  const description = succeeded ? "Trạng thái này được xác nhận từ server. Bạn có thể xem chi tiết đơn hàng và tiếp tục mua sắm." : failed ? "Giao dịch không hoàn tất. Kiểm tra chi tiết đơn trước khi thử lại." : recovery ? "Không thanh toán lại. Đội vận hành cần đối chiếu giao dịch với nhà cung cấp." : "Không đóng vai trò xác nhận thành công từ browser; hệ thống vẫn đang chờ callback có thẩm quyền.";

  return <ResultFrame tone={succeeded ? "success" : failed || recovery ? "danger" : "pending"} eyebrow={mode === "provider-return" ? "Đã nhận browser return" : mode === "success" ? "Đơn hàng" : "Kết quả thanh toán"} title={title} description={description} status={<OrderStatus status={status}/>} action={<><Link className="button primary" href={`/tai-khoan/don-hang/${order.data.orderId}`}>Xem chi tiết đơn</Link><Link className="button secondary" href="/san-pham">Tiếp tục mua sắm</Link></>}/>;
}

function ResultFrame({ tone, eyebrow, title, description, busy = false, status, action }: { tone: "success" | "danger" | "pending"; eyebrow: string; title: string; description: string; busy?: boolean; status?: React.ReactNode; action?: React.ReactNode }) {
  return <div className="payment-result-page container"><section className={`payment-result-card ${tone}`} aria-busy={busy}><span className="payment-result-icon" aria-hidden="true">{busy ? "…" : tone === "success" ? "✓" : tone === "danger" ? "!" : "↻"}</span><p className="eyebrow">{eyebrow}</p><h1>{title}</h1><p>{description}</p>{status}<div className="payment-result-actions">{action}</div><small>Chỉ IPN/webhook và order state phía server mới quyết định kết quả cuối cùng.</small></section></div>;
}
