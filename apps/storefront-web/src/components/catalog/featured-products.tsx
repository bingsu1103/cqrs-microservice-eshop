"use client";

import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import { catalogApi, catalogKeys } from "@/api/catalog/queries";
import { formatMoney } from "@/lib/format";
import { EmptyState, ErrorState, ProductGridSkeleton } from "@/components/ui/async-state";

export function FeaturedProducts() {
  const params = { page: 0, size: 4, sort: "UPDATED_DESC" as const };
  const query = useQuery({ queryKey: catalogKeys.productList(params), queryFn: () => catalogApi.listProducts(params) });
  if (query.isPending) return <ProductGridSkeleton />;
  if (query.isError) return <ErrorState onRetry={() => void query.refetch()} />;
  if (query.data.items.length === 0) return <EmptyState title="Chưa có sản phẩm" description="Các sản phẩm mới sẽ sớm xuất hiện tại đây." />;
  return (
    <div className="product-grid">
      {query.data.items.map((product) => (
        <article className="product-card" key={product.productId}>
          <Link className="product-image" href={`/san-pham/${product.slug}`} aria-label={`Xem ${product.name}`}>
            <span aria-hidden="true">TECH</span>
          </Link>
          <div className="product-card-body">
            <p className="product-kicker">Sản phẩm chính hãng</p>
            <h3><Link href={`/san-pham/${product.slug}`}>{product.name}</Link></h3>
            <p className="product-options">{Object.values(product.attributes).slice(0, 2).join(" · ") || `${product.skus.length} lựa chọn`}</p>
            <div className="product-card-footer"><strong>{formatMoney(product.minPrice)}</strong><span className="stock-badge">Còn hàng</span></div>
          </div>
        </article>
      ))}
    </div>
  );
}
