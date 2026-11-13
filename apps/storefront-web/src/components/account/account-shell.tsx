"use client";

import { useQuery } from "@tanstack/react-query";
import Link from "next/link";
import { authApi, authKeys } from "@/api/auth/queries";

export function AccountShell({ active, children }: { active: "overview" | "orders" | "profile"; children: React.ReactNode }) {
  const session = useQuery({ queryKey: authKeys.session, queryFn: authApi.session, staleTime: 30_000 });
  const user = session.data?.authenticated ? session.data.user : null;
  const displayName = user?.name ?? user?.username ?? "Tài khoản";
  const initials = displayName.split(/\s+/).filter(Boolean).slice(0, 2).map((part) => part[0]?.toUpperCase()).join("") || "TK";
  return <div className="account-page container"><nav className="breadcrumb"><Link href="/">Trang chủ</Link><span>/</span><span>Tài khoản</span></nav><div className="account-layout"><aside className="account-sidebar"><div className="account-avatar">{initials}</div><strong>{displayName}</strong><span>Tài khoản khách hàng</span><nav><Link className={active === "overview" ? "active" : ""} href="/tai-khoan">Tổng quan</Link><Link className={active === "orders" ? "active" : ""} href="/tai-khoan/don-hang">Đơn hàng</Link><Link className={active === "profile" ? "active" : ""} href="/tai-khoan/ho-so">Hồ sơ & bảo mật</Link></nav></aside><section className="account-content">{children}</section></div></div>;
}
