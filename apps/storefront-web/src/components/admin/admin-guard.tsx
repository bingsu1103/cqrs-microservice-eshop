"use client";

import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import { usePathname } from "next/navigation";
import { authApi, authKeys } from "@/api/auth/queries";
import { canAccessAdminPath } from "@/lib/roles";

export function AdminGuard({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  const session = useQuery({ queryKey: authKeys.session, queryFn: authApi.session, staleTime: 30_000 });
  if (session.isPending) return <div className="admin-gate" aria-busy="true"><span className="skeleton admin-gate-skeleton" /></div>;
  if (session.isError) return <div className="admin-gate" role="alert"><span>!</span><h1>Không thể xác minh quyền truy cập</h1><p>Hệ thống đang tạm thời không đọc được phiên đăng nhập. Khu vực bảo vệ vẫn được khóa an toàn.</p><button className="button primary" type="button" onClick={() => void session.refetch()}>Thử lại</button></div>;
  if (!session.data.authenticated) return <div className="admin-gate"><span>TE</span><h1>Đăng nhập Back-office</h1><p>Bạn cần đăng nhập bằng tài khoản nhân viên để tiếp tục.</p><Link className="button primary" href="/api/auth/login?returnTo=/admin">Đăng nhập</Link></div>;
  const allowed = canAccessAdminPath(session.data.user.roles, pathname);
  if (!allowed) return <div className="admin-gate"><span>403</span><h1>Không có quyền truy cập module này</h1><p>Tài khoản đã đăng nhập nhưng vai trò hiện tại không được phép thực hiện nghiệp vụ tại trang này.</p><div className="admin-form-actions"><Link className="button primary" href="/admin">Về tổng quan</Link><Link className="button secondary" href="/">Mở storefront</Link></div></div>;
  return children;
}
