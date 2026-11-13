import Link from "next/link";
import { FeaturedProducts } from "@/components/catalog/featured-products";

const categories = [
  { name: "Chuột", href: "/danh-muc/chuot", icon: "◉", copy: "Chính xác trong từng thao tác" },
  { name: "Bàn phím", href: "/danh-muc/ban-phim", icon: "⌨", copy: "Cảm giác gõ dành riêng cho bạn" },
  { name: "Màn hình", href: "/danh-muc/man-hinh", icon: "▣", copy: "Không gian hiển thị sắc nét" },
  { name: "Phụ kiện", href: "/danh-muc/phu-kien", icon: "◇", copy: "Hoàn thiện góc làm việc" },
];

export default function HomePage() {
  return (
    <>
      <section className="home-hero"><div className="container hero-grid"><div className="hero-copy"><p className="eyebrow">Không gian làm việc, được nâng cấp</p><h1>Công nghệ tốt hơn cho mỗi ý tưởng lớn.</h1><p>Khám phá thiết bị chính hãng được chọn lọc cho hiệu suất, sự thoải mái và phong cách của bạn.</p><div className="hero-actions"><Link className="button primary" href="/san-pham">Khám phá sản phẩm</Link><Link className="button ghost" href="/danh-muc/ban-phim">Xem bàn phím <span>→</span></Link></div><ul className="hero-proof"><li>Hàng chính hãng</li><li>Tồn kho minh bạch</li><li>Thanh toán an toàn</li></ul></div><div className="hero-visual" aria-label="Góc làm việc hiện đại với màn hình, bàn phím và chuột"><div className="monitor"><span>FOCUS</span></div><div className="keyboard-visual"/><div className="mouse-visual"/><div className="hero-float"><strong>Giao nhanh 2H</strong><span>Nội thành TP.HCM</span></div></div></div></section>
      <section className="section container" aria-labelledby="categories-title"><div className="section-heading"><div><p className="eyebrow">Danh mục nổi bật</p><h2 id="categories-title">Tìm đúng thiết bị cho bạn</h2></div><Link href="/san-pham">Xem tất cả <span>→</span></Link></div><div className="category-grid">{categories.map((category)=><Link className="category-card" href={category.href} key={category.name}><span className="category-icon" aria-hidden="true">{category.icon}</span><div><h3>{category.name}</h3><p>{category.copy}</p></div><span aria-hidden="true">→</span></Link>)}</div></section>
      <section className="section section-tint" aria-labelledby="featured-title"><div className="container"><div className="section-heading"><div><p className="eyebrow">Được yêu thích</p><h2 id="featured-title">Sản phẩm nổi bật</h2><p>Cập nhật trực tiếp từ Catalog Service.</p></div><Link href="/san-pham">Mua sắm ngay <span>→</span></Link></div><FeaturedProducts/></div></section>
      <section className="benefits container" aria-label="Cam kết dịch vụ"><article><span>✓</span><div><h3>Hàng chính hãng</h3><p>Nguồn gốc rõ ràng, bảo hành đầy đủ.</p></div></article><article><span>▦</span><div><h3>Tồn kho minh bạch</h3><p>Biết chính xác tình trạng trước khi mua.</p></div></article><article><span>⌁</span><div><h3>Thanh toán an toàn</h3><p>Dữ liệu thẻ do nhà cung cấp bảo mật xử lý.</p></div></article><article><span>♧</span><div><h3>Luôn sẵn sàng hỗ trợ</h3><p>Đồng hành trước và sau khi đặt hàng.</p></div></article></section>
      <footer className="site-footer"><div className="container footer-grid"><div><Link className="brand footer-brand" href="/"><span>TE</span>Technology Eshop</Link><p>Thiết bị công nghệ được tuyển chọn cho góc làm việc hiện đại.</p></div><div><h3>Khám phá</h3><Link href="/san-pham">Sản phẩm</Link><Link href="/thuong-hieu">Thương hiệu</Link></div><div><h3>Hỗ trợ</h3><Link href="/tai-khoan/don-hang">Tra cứu đơn</Link><Link href="/ho-tro">Liên hệ</Link></div><div><h3>Chính sách</h3><Link href="/chinh-sach/bao-mat">Bảo mật</Link><Link href="/chinh-sach/doi-tra">Đổi trả</Link></div></div></footer>
    </>
  );
}
