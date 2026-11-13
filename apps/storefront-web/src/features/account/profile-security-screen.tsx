"use client";

import { useQuery } from "@tanstack/react-query";
import Link from "next/link";
import { authApi, authKeys } from "@/api/auth/queries";
import { AccountShell } from "@/components/account/account-shell";

export function ProfileSecurityScreen() {
  const session = useQuery({ queryKey: authKeys.session, queryFn: authApi.session });
  if (session.isPending) return <AccountShell active="profile"><div className="skeleton cart-summary-skeleton"/></AccountShell>;
  if (session.isError || !session.data.authenticated) return <AccountShell active="profile"><div className="cart-gate"><h1>Đăng nhập để quản lý tài khoản</h1><Link className="button primary" href="/api/auth/login?returnTo=/tai-khoan/ho-so">Đăng nhập</Link></div></AccountShell>;
  const user = session.data.user;
  return <AccountShell active="profile"><header className="account-heading"><div><p className="eyebrow">Tài khoản</p><h1>Hồ sơ & bảo mật</h1><p>Thông tin định danh an toàn do Keycloak cung cấp.</p></div></header><section className="profile-card"><h2>Thông tin hồ sơ</h2><dl><div><dt>Tên hiển thị</dt><dd>{user.name ?? "Chưa cập nhật"}</dd></div><div><dt>Email</dt><dd>{user.email ?? "Chưa cập nhật"}</dd></div><div><dt>Tên đăng nhập</dt><dd>{user.username ?? "—"}</dd></div></dl></section><section className="security-list"><h2>Bảo mật tài khoản</h2><div className="security-row"><span><strong>Mật khẩu, MFA và passkey</strong><small>Được quản lý tại Keycloak. Account Console URL chưa được cấu hình cho storefront.</small></span><b>Keycloak</b></div></section><div className="privacy-note"><strong>Technology Eshop không lưu thông tin thẻ thanh toán.</strong><p>Thông tin thẻ được nhập và xử lý trực tiếp trong vùng bảo mật của nhà cung cấp.</p></div></AccountShell>;
}
