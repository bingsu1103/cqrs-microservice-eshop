"use client";

import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import { authApi, authKeys } from "@/api/auth/queries";

const ADMIN_ROLES = new Set(["ESHOP_ADMIN", "CATALOG_MANAGER", "INVENTORY_MANAGER", "ORDER_MANAGER"]);

export function AdminGuard({ children }: { children: React.ReactNode }) {
  const session = useQuery({ queryKey: authKeys.session, queryFn: authApi.session, staleTime: 30_000 });
  if (session.isPending) return <div className="admin-gate" aria-busy="true"><span className="skeleton admin-gate-skeleton" /></div>;
  if (session.isError) return <div className="admin-gate" role="alert"><span>!</span><h1>Không thể xác minh quyền truy cập</h1><p>Hệ thống đang tạm thời không đọc được phiên đăng nhập. Khu vực bảo vệ vẫn được khóa an toàn.</p><button className="button primary" type="button" onClick={() => void session.refetch()}>Thử lại</button></div>;
  if (!session.data.authenticated) return <div className="admin-gate"><span>♙</span><h1>Đăng nhập Back-office</h1><p>Bạn cần đăng nhập bằng tài khoản nhân viên để tiếp tục.</p><Link className="button primary" href="/api/auth/login?returnTo=/admin">Đăng nhập</Link></div>;
  const allowed = session.data.user.roles.some((role) => ADMIN_ROLES.has(role.replace(/^ROLE_/, "")));
  if (!allowed) return <div className="admin-gate"><span>403</span><h1>Không có quyền truy cập</h1><p>Vai trò hiện tại không được phép vào khu vực vận hành.</p><Link className="button secondary" href="/">Về storefront</Link></div>;
  return children;
}
