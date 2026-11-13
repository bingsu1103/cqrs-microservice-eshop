"use client";

import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import { catalogApi, catalogKeys } from "@/api/catalog/queries";
import { EmptyState, ErrorState, ProductGridSkeleton } from "@/components/ui/async-state";
import { ProductCard } from "@/components/catalog/product-card";
import type { CatalogSearch } from "@/features/catalog/catalog-search";

const sortLabels = { UPDATED_DESC: "Mới cập nhật", PRICE_ASC: "Giá tăng dần", PRICE_DESC: "Giá giảm dần", NAME_ASC: "Tên A–Z" } as const;

function pageHref(params: CatalogSearch, page: number) {
  const search = new URLSearchParams();
  for (const [key, value] of Object.entries({ ...params, page })) if (value !== undefined && value !== "") search.set(key, String(value));
  return `/san-pham?${search}`;
}

export function CatalogScreen({ params }: { params: CatalogSearch }) {
  const request = { keyword: params.q, brandId: params.brandId, categoryId: params.categoryId, minPrice: params.minPrice, maxPrice: params.maxPrice, page: params.page, size: 12, sort: params.sort };
  const products = useQuery({ queryKey: catalogKeys.productList(request), queryFn: () => catalogApi.listProducts(request) });
  return (
    <div className="catalog-page container">
      <nav className="breadcrumb" aria-label="Breadcrumb"><Link href="/">Trang chủ</Link><span>/</span><span>Sản phẩm</span></nav>
      <header className="catalog-heading"><div><p className="eyebrow">Technology Eshop</p><h1>{params.q ? `Kết quả cho “${params.q}”` : "Tất cả sản phẩm"}</h1><p>{products.data ? `${products.data.totalElements} sản phẩm phù hợp` : "Chuột, bàn phím, màn hình và phụ kiện chính hãng"}</p></div></header>
      <div className="catalog-layout">
        <aside className="filter-panel" aria-label="Bộ lọc sản phẩm">
          <form action="/san-pham" method="get"><h2>Bộ lọc</h2><label>Từ khóa<input defaultValue={params.q} name="q" placeholder="Tên sản phẩm…"/></label><fieldset><legend>Khoảng giá</legend><label>Từ<input defaultValue={params.minPrice} inputMode="numeric" min="0" name="minPrice" type="number" placeholder="0 ₫"/></label><label>Đến<input defaultValue={params.maxPrice} inputMode="numeric" min="0" name="maxPrice" type="number" placeholder="20.000.000 ₫"/></label></fieldset><button className="button primary" type="submit">Áp dụng bộ lọc</button><Link className="clear-filter" href="/san-pham">Xóa tất cả</Link></form>
        </aside>
        <section aria-live="polite">
          <form className="catalog-toolbar" action="/san-pham"><input type="hidden" name="q" value={params.q ?? ""}/><input type="hidden" name="minPrice" value={params.minPrice ?? ""}/><input type="hidden" name="maxPrice" value={params.maxPrice ?? ""}/><label>Sắp xếp<select defaultValue={params.sort} name="sort" onChange={(event)=>event.currentTarget.form?.requestSubmit()}>{Object.entries(sortLabels).map(([value,label])=><option value={value} key={value}>{label}</option>)}</select></label></form>
          {products.isPending ? <ProductGridSkeleton count={8}/> : products.isError ? <ErrorState onRetry={()=>void products.refetch()}/> : products.data.items.length===0 ? <EmptyState title="Không tìm thấy sản phẩm" description="Thử xóa bộ lọc hoặc dùng từ khóa khác."/> : <><div className="product-grid">{products.data.items.map(product=><ProductCard product={product} key={product.productId}/>)}</div><nav className="pagination" aria-label="Phân trang">{params.page>0&&<Link href={pageHref(params,params.page-1)}>← Trước</Link>}<span>Trang {params.page+1} / {Math.max(products.data.totalPages,1)}</span>{params.page+1<products.data.totalPages&&<Link href={pageHref(params,params.page+1)}>Sau →</Link>}</nav></>}
        </section>
      </div>
    </div>
  );
}
