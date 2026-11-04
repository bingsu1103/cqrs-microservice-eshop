"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";

type SessionState = {
  authenticated: boolean;
  user: null | { name?: string; username?: string };
};

export function AuthControls() {
  const router = useRouter();
  const [session, setSession] = useState<SessionState | null>(null);

  useEffect(() => {
    fetch("/api/auth/session", { cache: "no-store" })
      .then((response) => response.json() as Promise<SessionState>)
      .then(setSession)
      .catch(() => setSession({ authenticated: false, user: null }));
  }, []);

  async function logout() {
    const csrf = await fetch("/api/auth/csrf", { cache: "no-store" });
    if (!csrf.ok) return;
    const { csrfToken } = await csrf.json() as { csrfToken: string };
    const response = await fetch("/api/auth/logout", {
      method: "POST",
      headers: { "x-csrf-token": csrfToken },
    });
    if (response.ok) {
      setSession({ authenticated: false, user: null });
      router.replace("/");
      router.refresh();
    }
  }

  if (session === null) return <span className="auth-status" aria-label="Đang kiểm tra phiên">...</span>;
  if (!session.authenticated) return <a href="/api/auth/login?returnTo=/">Đăng nhập</a>;
  return (
    <div className="auth-controls">
      <span>{session.user?.name ?? session.user?.username ?? "Tài khoản"}</span>
      <button type="button" onClick={logout}>Đăng xuất</button>
    </div>
  );
}
