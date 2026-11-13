"use client";

import { useQuery } from "@tanstack/react-query";
import Link from "next/link";
import { authApi, authKeys } from "@/api/auth/queries";
import { orderApi, orderKeys } from "@/api/order/mutations";
import { AccountShell } from "@/components/account/account-shell";
import { OrderStatus } from "@/components/order/order-status";
import { formatMoney } from "@/lib/format";

export function AccountOverviewScreen() {
  const orders = useQuery({ queryKey: orderKeys.list(), queryFn: () => orderApi.list(0, 5) });
  const session = useQuery({ queryKey: authKeys.session, queryFn: authApi.session, staleTime: 30_000 });
  const recovery = orders.data?.content.filter((order) => order.status === "PAYMENT_RECOVERY_REQUIRED") ?? [];
  const user = session.data?.authenticated ? session.data.user : null;
  return <AccountShell active="overview"><header className="account-heading"><div><p className="eyebrow">Tài khoản của bạn</p><h1>{user?.name || user?.username ? `Xin chào, ${user.name ?? user.username}` : "Tổng quan tài khoản"}</h1><p>Theo dõi đơn hàng và quản lý bảo mật tại một nơi.</p></div></header>{recovery.length > 0 && <div className="recovery-banner"><h2>Có giao dịch cần xác minh</h2><p>Không thanh toán lại. Hãy mở chi tiết đơn để nhận hướng dẫn hỗ trợ.</p><Link href={`/tai-khoan/don-hang/${recovery[0].orderId}`}>Xem đơn hàng →</Link></div>}<div className="account-metrics"><article><span>Đơn gần đây</span><strong>{orders.data?.totalElements ?? "—"}</strong></article><article><span>Đang xử lý</span><strong>{orders.data?.content.filter((order) => ["PENDING", "STOCK_RESERVED", "PAID"].includes(order.status)).length ?? "—"}</strong></article><article><span>Chờ thanh toán</span><strong>{orders.data?.content.filter((order) => order.status === "PAYMENT_PENDING").length ?? "—"}</strong></article></div><section className="account-section"><div className="section-heading"><h2>Đơn hàng gần đây</h2><Link href="/tai-khoan/don-hang">Xem tất cả →</Link></div>{orders.isPending ? <div className="skeleton cart-summary-skeleton"/> : orders.isError ? <div className="checkout-alert danger">Chưa thể tải đơn hàng.</div> : orders.data.content.length === 0 ? <div className="account-empty"><p>Bạn chưa có đơn hàng nào.</p><Link className="button primary" href="/san-pham">Bắt đầu mua sắm</Link></div> : orders.data.content.slice(0, 3).map((order) => <div className="overview-order" key={order.orderId}><div><strong>{order.orderNumber}</strong><span>{order.lines.length} dòng sản phẩm</span></div><strong>{formatMoney(order.totalAmount)}</strong><OrderStatus status={order.status}/><Link href={`/tai-khoan/don-hang/${order.orderId}`}>Xem →</Link></div>)}</section><section className="quick-links"><Link href="/tai-khoan/don-hang"><strong>Đơn hàng</strong><span>Xem lịch sử và trạng thái →</span></Link><Link href="/tai-khoan/ho-so"><strong>Hồ sơ & bảo mật</strong><span>Thông tin định danh từ Keycloak →</span></Link></section></AccountShell>;
}
