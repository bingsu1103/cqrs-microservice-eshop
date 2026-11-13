import Link from "next/link";
import type { Product } from "@/api/catalog/schemas";
import { formatMoney } from "@/lib/format";

export function ProductCard({ product }: { product: Product }) {
  return <article className="product-card"><Link className="product-image" href={`/san-pham/${product.slug}`} aria-label={`Xem ${product.name}`}><span aria-hidden="true">TECH</span></Link><div className="product-card-body"><p className="product-kicker">{product.skus.length} lựa chọn</p><h3><Link href={`/san-pham/${product.slug}`}>{product.name}</Link></h3><p className="product-options">{Object.values(product.attributes).slice(0,2).join(" · ")||"Sản phẩm công nghệ chính hãng"}</p><div className="product-card-footer"><strong>{product.minPrice===product.maxPrice?formatMoney(product.minPrice):`Từ ${formatMoney(product.minPrice)}`}</strong><span className="stock-badge">Còn hàng</span></div></div></article>;
}
