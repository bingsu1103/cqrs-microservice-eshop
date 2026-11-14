"use client";

import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import { useRouter, useSearchParams } from "next/navigation";
import { catalogApi, catalogKeys, type ProductListParams } from "@/api/catalog/queries";
import { inventoryApi, inventoryKeys } from "@/api/inventory/queries";
import { formatDateTime } from "@/lib/format";

const productStatuses = ["ALL", "DRAFT", "ACTIVE", "ARCHIVED"] as const;
const stockFilters = ["ALL", "LOW", "UNINITIALIZED"] as const;

export function InventoryLookupScreen() {
  const search = useSearchParams();
  const router = useRouter();
  const page = Math.max(0, Number(search.get("page") ?? 0) || 0);
  const keyword = search.get("q")?.slice(0, 100) || undefined;
  const statusRaw = search.get("status") ?? "ALL";
  const status = productStatuses.includes(statusRaw as typeof productStatuses[number]) ? statusRaw as typeof productStatuses[number] : "ALL";
  const stockRaw = search.get("stock") ?? "ALL";
  const stockFilter = stockFilters.includes(stockRaw as typeof stockFilters[number]) ? stockRaw as typeof stockFilters[number] : "ALL";
  const params: ProductListParams = { keyword, status: status === "ALL" ? undefined : status, page, size: 20, sort: "UPDATED_DESC" };
  const products = useQuery({ queryKey: catalogKeys.adminProducts(params), queryFn: () => catalogApi.adminListProducts(params) });
  const catalogRows = products.data?.items.flatMap((product) => product.skus.map((sku) => ({ product, sku }))) ?? [];
  const skuIds = catalogRows.map(({ sku }) => sku.skuId);
  const inventory = useQuery({
    queryKey: inventoryKeys.adminBatch(skuIds),
    queryFn: () => inventoryApi.adminBatch(skuIds),
    enabled: skuIds.length > 0,
  });
  const inventoryBySku = new Map(inventory.data?.map((item) => [item.skuId, item]));
  const rows = catalogRows.filter(({ sku }) => {
    const stock = inventoryBySku.get(sku.skuId);
    if (stockFilter === "UNINITIALIZED") return !stock;
    if (stockFilter === "LOW") return !stock || stock.available <= 10;
    return true;
  });

  function navigate(next: Record<string, string | number | undefined>) {
    const value = new URLSearchParams(search);
    Object.entries(next).forEach(([key, item]) => item === undefined || item === "" ? value.delete(key) : value.set(key, String(item)));
    router.push(`/admin/inventory?${value}`);
  }

  return <>
    <header className="admin-page-heading"><div><p>Kho hàng / Inventory</p><h1>Tồn kho theo Catalog SKU</h1><span>Mỗi SKU trong Catalog luôn xuất hiện; SKU chưa nhập kho được hiển thị với số lượng 0.</span></div></header>
    <section className="admin-panel admin-products-panel">
      <div className="admin-list-toolbar"><form onSubmit={(event) => { event.preventDefault(); const form = new FormData(event.currentTarget); navigate({ q: String(form.get("q") ?? ""), page: 0 }); }}><input defaultValue={keyword} name="q" placeholder="Tìm tên sản phẩm hoặc slug…"/><button type="submit">Tìm kiếm</button></form><label>Trạng thái sản phẩm<select value={status} onChange={(event) => navigate({ status: event.target.value === "ALL" ? undefined : event.target.value, page: 0 })}>{productStatuses.map((value) => <option value={value} key={value}>{value}</option>)}</select></label><label>Tồn kho trên trang<select value={stockFilter} onChange={(event) => navigate({ stock: event.target.value === "ALL" ? undefined : event.target.value })}><option value="ALL">Tất cả SKU</option><option value="LOW">Available ≤ 10</option><option value="UNINITIALIZED">Chưa khởi tạo</option></select></label></div>
      {products.isPending || (skuIds.length > 0 && inventory.isPending) ? <div className="skeleton admin-table-skeleton"/> : products.isError ? <div className="admin-alert danger"><div><strong>Không thể tải SKU từ Catalog</strong><p>{products.error.message}</p></div><button className="button secondary" onClick={() => void products.refetch()}>Thử lại</button></div> : inventory.isError ? <div className="admin-alert danger"><div><strong>Không thể tải số lượng tồn kho</strong><p>{inventory.error.message}</p></div><button className="button secondary" onClick={() => void inventory.refetch()}>Thử lại</button></div> : rows.length === 0 ? <div className="admin-empty"><strong>Không có SKU phù hợp bộ lọc.</strong><p>Thử đổi từ khóa, trạng thái sản phẩm hoặc bộ lọc tồn kho.</p></div> : <div className="admin-table-wrap"><table className="admin-table inventory-catalog-table"><thead><tr><th>Sản phẩm / SKU</th><th>Product status</th><th>On hand</th><th>Reserved</th><th>Available</th><th>Cập nhật kho</th><th><span className="sr-only">Tác vụ</span></th></tr></thead><tbody>{rows.map(({ product, sku }) => { const stock = inventoryBySku.get(sku.skuId); const label = `${product.name} — ${sku.code}`; const adjustParams = new URLSearchParams({ skuId: sku.skuId, label, productId: product.productId }); return <tr key={sku.skuId}><td><div className="admin-product-cell"><span className="admin-product-thumb">SKU</span><div><strong>{product.name}</strong><small>{sku.code}{Object.values(sku.optionValues).length ? ` · ${Object.values(sku.optionValues).join(" / ")}` : ""}</small></div></div></td><td><span className={`admin-status ${product.status.toLowerCase()}`}>{product.status}</span></td><td>{stock?.onHand ?? 0}</td><td>{stock?.reserved ?? 0}</td><td><span className={`admin-status ${(stock?.available ?? 0) <= 10 ? "draft" : "active"}`}>{stock?.available ?? 0}</span></td><td>{stock ? formatDateTime(stock.updatedAt) : <span className="inventory-uninitialized">Chưa khởi tạo</span>}</td><td><div className="taxonomy-actions">{stock && <Link className="admin-row-action" href={`/admin/inventory/${sku.skuId}/ledger`}>Ledger</Link>}<Link className="admin-row-action" href={`/admin/inventory/adjust?${adjustParams}`}>Điều chỉnh</Link></div></td></tr>; })}</tbody></table></div>}
      {products.data && <nav className="admin-pagination"><span>{products.data.totalElements} sản phẩm · {catalogRows.length} SKU ở trang này</span><button disabled={page === 0} onClick={() => navigate({ page: page - 1 })}>← Trước</button><span>Trang {page + 1} / {Math.max(products.data.totalPages, 1)}</span><button disabled={page + 1 >= products.data.totalPages} onClick={() => navigate({ page: page + 1 })}>Sau →</button></nav>}
    </section>
  </>;
}
