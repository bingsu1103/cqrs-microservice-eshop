"use client";

import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { orderApi, orderKeys } from "@/api/order/mutations";
import { AccountShell } from "@/components/account/account-shell";
import { OrderStatus } from "@/components/order/order-status";
import { formatDateTime, formatMoney } from "@/lib/format";
import { ApiError } from "@/api/core/problem";

type Tab = "ALL" | "PROCESSING" | "PAYMENT" | "DONE" | "CANCELLED" | "REFUNDED";
const tabs: [Tab, string][] = [["ALL", "Tất cả"], ["PROCESSING", "Đang xử lý"], ["PAYMENT", "Thanh toán"], ["DONE", "Hoàn tất"], ["CANCELLED", "Đã hủy"], ["REFUNDED", "Hoàn tiền"]];
const statusByTab: Record<Tab, string | undefined> = {
  ALL: undefined,
  PROCESSING: "PENDING,STOCK_RESERVED,PAID,CANCELLING",
  PAYMENT: "PAYMENT_PENDING,PAYMENT_FAILED,PAYMENT_RECOVERY_REQUIRED",
  DONE: "CONFIRMED",
  CANCELLED: "CANCELLED",
  REFUNDED: "REFUNDED",
};

export function OrdersScreen() {
  const [tab, setTab] = useState<Tab>("ALL");
  const [page, setPage] = useState(0);
  const status = statusByTab[tab];
  const orders = useQuery({ queryKey: orderKeys.list(page, status), queryFn: () => orderApi.list(page, 20, status) });
  if (orders.isError && orders.error instanceof ApiError && orders.error.status === 401) return <AccountShell active="orders"><div className="cart-gate"><h1>Đăng nhập để xem đơn hàng</h1><Link className="button primary" href="/api/auth/login?returnTo=/tai-khoan/don-hang">Đăng nhập</Link></div></AccountShell>;
  return <AccountShell active="orders"><header className="account-heading"><div><p className="eyebrow">Lịch sử mua hàng</p><h1>Đơn hàng của tôi</h1></div></header><div className="order-tabs" role="tablist">{tabs.map(([value, label]) => <button role="tab" aria-selected={tab === value} className={tab === value ? "active" : ""} onClick={() => { setTab(value); setPage(0); }} key={value}>{label}</button>)}</div>{orders.isPending ? <div className="skeleton cart-summary-skeleton"/> : orders.isError ? <div className="checkout-alert danger">Chưa thể tải đơn hàng. <button onClick={() => void orders.refetch()}>Thử lại</button></div> : orders.data.content.length === 0 ? <div className="account-empty"><h2>Chưa có đơn hàng trong nhóm này</h2><Link className="button primary" href="/san-pham">Khám phá sản phẩm</Link></div> : <><div className="orders-list">{orders.data.content.map((order) => <article className="order-row" key={order.orderId}><div><strong>{order.orderNumber}</strong><span>{formatDateTime(order.createdAt)}</span></div><div className="order-thumbs">{order.lines.slice(0, 3).map((line) => <span title={line.productName} key={line.skuId}>TECH</span>)}</div><div><span>{order.lines.reduce((sum, line) => sum + line.quantity, 0)} sản phẩm</span><strong>{formatMoney(order.totalAmount)}</strong></div><OrderStatus status={order.status}/><Link className="button secondary" href={`/tai-khoan/don-hang/${order.orderId}`}>Xem chi tiết</Link></article>)}</div><nav className="account-pagination" aria-label="Phân trang đơn hàng"><span>{orders.data.totalElements} đơn hàng</span><button disabled={page === 0} onClick={() => setPage((value) => value - 1)}>← Trước</button><span>Trang {page + 1} / {Math.max(orders.data.totalPages, 1)}</span><button disabled={page + 1 >= orders.data.totalPages} onClick={() => setPage((value) => value + 1)}>Sau →</button></nav></>}</AccountShell>;
}
