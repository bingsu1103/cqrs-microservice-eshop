import type { Metadata } from "next";
import Link from "next/link";
import "./styles.css";
import "./admin-media.css";
import "./system-state.css";
import "./admin-operations.css";
import "./admin-inventory.css";
import "./admin-order.css";
import { AuthControls } from "@/components/auth-controls";
import { QueryProvider } from "@/providers/query-provider";

export const metadata: Metadata = {
  metadataBase: new URL(process.env.APP_BASE_URL ?? "http://localhost:3000"),
  title: { default: "Technology Eshop", template: "%s | Technology Eshop" },
  description: "Chuột, bàn phím, màn hình và phụ kiện công nghệ chính hãng.",
  openGraph: {
    title: "Technology Eshop",
    description: "Thiết bị công nghệ cho góc làm việc hiện đại.",
    locale: "vi_VN",
    type: "website",
  },
};

export default function RootLayout({ children }: Readonly<{ children: React.ReactNode }>) {
  return (
    <html lang="vi">
      <body>
        <QueryProvider>
          <div className="announcement"><span>Miễn phí giao hàng cho đơn từ 1.000.000 ₫</span><span>Đổi trả trong 7 ngày</span><span>Hỗ trợ 08:00–22:00</span></div>
          <header className="site-header">
            <div className="header-main container">
              <Link className="brand" href="/" aria-label="Technology Eshop - Trang chủ"><span>TE</span>Technology Eshop</Link>
              <form className="header-search" action="/tim-kiem" role="search">
                <label className="sr-only" htmlFor="site-search">Tìm kiếm sản phẩm</label>
                <input id="site-search" name="q" placeholder="Bạn đang tìm sản phẩm gì?" />
                <button type="submit" aria-label="Tìm kiếm">⌕</button>
              </form>
              <nav className="header-actions" aria-label="Tác vụ tài khoản">
                <Link href="/tai-khoan/don-hang">Đơn hàng</Link>
                <Link className="cart-link" href="/gio-hang">Giỏ hàng <span>0</span></Link>
                <AuthControls />
              </nav>
            </div>
            <nav className="category-nav container" aria-label="Danh mục sản phẩm">
              <Link href="/san-pham">Sản phẩm</Link><Link href="/danh-muc/chuot">Chuột</Link><Link href="/danh-muc/ban-phim">Bàn phím</Link><Link href="/danh-muc/man-hinh">Màn hình</Link><Link href="/danh-muc/phu-kien">Phụ kiện</Link><Link href="/thuong-hieu">Thương hiệu</Link>
            </nav>
          </header>
          <main>{children}</main>
        </QueryProvider>
      </body>
    </html>
  );
}
