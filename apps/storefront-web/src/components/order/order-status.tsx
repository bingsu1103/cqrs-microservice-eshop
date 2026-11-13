import type { Order } from "@/api/order/schemas";

const labels:Record<Order["status"],string>={PENDING:"Đang tạo đơn",STOCK_RESERVED:"Đã giữ hàng",PAYMENT_PENDING:"Chờ thanh toán",PAID:"Đã thanh toán",CONFIRMED:"Đã xác nhận",CANCELLING:"Đang hủy",CANCELLED:"Đã hủy",PAYMENT_FAILED:"Thanh toán thất bại",REFUNDED:"Đã hoàn tiền",PAYMENT_RECOVERY_REQUIRED:"Cần xác minh thanh toán"};
export function OrderStatus({status}:{status:Order["status"]}){const danger=["CANCELLED","PAYMENT_FAILED","PAYMENT_RECOVERY_REQUIRED"].includes(status);const success=["CONFIRMED","PAID","REFUNDED"].includes(status);return <span className={`order-status ${danger?"danger":success?"success":"pending"}`}>{labels[status]}</span>}
export const orderStatusLabel=(status:Order["status"])=>labels[status];
