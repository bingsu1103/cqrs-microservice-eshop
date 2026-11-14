"use client";

import Link from "next/link";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useRouter, useSearchParams } from "next/navigation";
import { catalogCommands } from "@/api/catalog/commands";
import { catalogApi, catalogKeys, type ProductListParams } from "@/api/catalog/queries";
import { formatDateTime, formatMoney } from "@/lib/format";

const statuses = ["ALL", "DRAFT", "ACTIVE", "ARCHIVED"] as const;

export function AdminProductsScreen() {
  const search = useSearchParams(); const router = useRouter();
  const client = useQueryClient();
  const statusRaw = search.get("status") ?? "ALL";
  const status = statuses.includes(statusRaw as typeof statuses[number]) ? statusRaw as typeof statuses[number] : "ALL";
  const page = Math.max(0, Number(search.get("page") ?? 0) || 0);
  const keyword = search.get("q")?.slice(0, 100) || undefined;
  const params: ProductListParams = { status: status === "ALL" ? undefined : status, keyword, page, size: 20, sort: "UPDATED_DESC" };
  const products = useQuery({ queryKey: catalogKeys.adminProducts(params), queryFn: () => catalogApi.adminListProducts(params) });
  const changeStatus = useMutation({
    mutationFn: ({ productId, next }: { productId: string; next: "ACTIVE" | "ARCHIVED" }) => catalogCommands.changeProductStatus(productId, next),
    onSuccess: async () => {
      await Promise.all([
        client.invalidateQueries({ queryKey: [...catalogKeys.all, "admin", "products"] }),
        client.invalidateQueries({ queryKey: catalogKeys.products() }),
      ]);
    },
  });
  function navigate(next: Record<string, string | number | undefined>) { const value = new URLSearchParams(search); Object.entries(next).forEach(([key, item]) => item === undefined || item === "" ? value.delete(key) : value.set(key, String(item))); router.push(`/admin/catalog/products?${value}`); }
  return <><header className="admin-page-heading"><div><p>Catalog / Sản phẩm</p><h1>Quản lý sản phẩm</h1><span>Tạo, cập nhật SKU, giá và trạng thái catalog.</span></div><Link className="button primary" href="/admin/catalog/products/new">+ Tạo sản phẩm</Link></header><section className="admin-panel admin-products-panel"><div className="admin-list-toolbar"><form onSubmit={(event) => { event.preventDefault(); const form = new FormData(event.currentTarget); navigate({ q: String(form.get("q") ?? ""), page: 0 }); }}><input defaultValue={keyword} name="q" placeholder="Tìm tên hoặc slug…"/><button type="submit">Tìm kiếm</button></form><label>Trạng thái<select value={status} onChange={(event) => navigate({ status: event.target.value === "ALL" ? undefined : event.target.value, page: 0 })}>{statuses.map((value) => <option key={value}>{value}</option>)}</select></label></div>{changeStatus.isError && <div className="admin-alert danger"><div><strong>Không thể đổi trạng thái sản phẩm</strong><p>{changeStatus.error.message}</p></div></div>}{products.isPending ? <div className="skeleton admin-table-skeleton"/> : products.isError ? <div className="admin-alert danger"><div><strong>Không thể tải danh sách sản phẩm</strong><p>Kiểm tra Gateway/Catalog Service rồi thử lại.</p></div><button className="button secondary" onClick={() => void products.refetch()}>Thử lại</button></div> : products.data.items.length === 0 ? <div className="admin-empty"><h2>Không có sản phẩm phù hợp</h2><button className="button secondary" onClick={() => router.push("/admin/catalog/products")}>Xóa bộ lọc</button></div> : <div className="admin-table-wrap"><table className="admin-table"><thead><tr><th><input type="checkbox" aria-label="Chọn tất cả"/></th><th>Sản phẩm</th><th>SKU</th><th>Khoảng giá</th><th>Trạng thái</th><th>Cập nhật</th><th><span className="sr-only">Tác vụ</span></th></tr></thead><tbody>{products.data.items.map((product) => <tr key={product.productId}><td><input type="checkbox" aria-label={`Chọn ${product.name}`}/></td><td><div className="admin-product-cell"><span className="admin-product-thumb">TECH</span><div><strong>{product.name}</strong><small>{product.slug}</small></div></div></td><td>{product.skus.length}</td><td>{product.minPrice === product.maxPrice ? formatMoney(product.minPrice) : `${formatMoney(product.minPrice)} – ${formatMoney(product.maxPrice)}`}</td><td><span className={`admin-status ${product.status.toLowerCase()}`}>{product.status}</span></td><td>{formatDateTime(product.updatedAt)}</td><td><div className="taxonomy-actions"><Link className="admin-row-action" href={`/admin/catalog/products/${product.productId}/edit`}>Sửa</Link>{product.status !== "ARCHIVED" && <button disabled={changeStatus.isPending} onClick={() => { const next = product.status === "DRAFT" ? "ACTIVE" : "ARCHIVED"; if (window.confirm(`${next === "ACTIVE" ? "Activate" : "Archive"} ${product.name}?`)) changeStatus.mutate({ productId: product.productId, next }); }}>{product.status === "DRAFT" ? "Activate" : "Archive"}</button>}</div></td></tr>)}</tbody></table></div>} {products.data && <nav className="admin-pagination"><button disabled={page === 0} onClick={() => navigate({ page: page - 1 })}>← Trước</button><span>Trang {page + 1} / {Math.max(products.data.totalPages, 1)}</span><button disabled={page + 1 >= products.data.totalPages} onClick={() => navigate({ page: page + 1 })}>Sau →</button></nav>}</section></>;
}
