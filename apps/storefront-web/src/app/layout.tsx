import type { Metadata } from "next";
import Link from "next/link";
import "./styles.css";

export const metadata: Metadata = {
  title: "Technology Eshop",
  description: "Technology products storefront",
};

export default function RootLayout({ children }: Readonly<{ children: React.ReactNode }>) {
  return (
    <html lang="vi">
      <body>
        <header className="site-header">
          <Link className="brand" href="/">Technology Eshop</Link>
          <nav aria-label="Điều hướng chính">
            <a href="/api/auth/login?returnTo=/">Đăng nhập</a>
          </nav>
        </header>
        <main>{children}</main>
      </body>
    </html>
  );
}
