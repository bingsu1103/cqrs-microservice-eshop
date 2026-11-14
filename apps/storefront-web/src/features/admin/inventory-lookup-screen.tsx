"use client";

import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { z } from "zod";
import { inventoryApi, inventoryKeys } from "@/api/inventory/queries";
import { formatDateTime } from "@/lib/format";

export function InventoryLookupScreen() {
  const [input, setInput] = useState("");
  const [skuId, setSkuId] = useState("");
  const [lowStock, setLowStock] = useState(false);
  const [page, setPage] = useState(0);
  const valid = !skuId || z.string().uuid().safeParse(skuId).success;
  const params = { skuId: skuId || undefined, lowStock, threshold: 10, page, size: 20 };
  const stock = useQuery({ queryKey: inventoryKeys.adminList(params), queryFn: () => inventoryApi.adminList(params), enabled: valid });

  return <><header className="admin-page-heading"><div><p>Kho hàng / Inventory</p><h1>Tổng quan tồn kho</h1><span>Read model vận hành theo SKU, ưu tiên phát hiện hàng sắp hết.</span></div><Link className="button primary" href="/admin/inventory/adjust">+ Chọn SKU & điều chỉnh</Link></header><section className="admin-panel admin-products-panel"><div className="admin-list-toolbar"><form onSubmit={(event) => { event.preventDefault(); setSkuId(input.trim()); setPage(0); }}><input value={input} onChange={(event) => setInput(event.target.value)} placeholder="Lọc theo SKU UUID…"/><button type="submit">Lọc</button></form><label><span>Phạm vi</span><select value={lowStock ? "LOW" : "ALL"} onChange={(event) => { setLowStock(event.target.value === "LOW"); setPage(0); }}><option value="ALL">Tất cả tồn kho</option><option value="LOW">Available ≤ 10</option></select></label></div>{!valid ? <div className="admin-alert danger"><strong>SKU ID phải là UUID hợp lệ.</strong></div> : stock.isPending ? <div className="skeleton admin-table-skeleton"/> : stock.isError ? <div className="admin-alert danger"><div><strong>Không thể tải tồn kho</strong><p>{stock.error.message}</p></div><button className="button secondary" onClick={() => void stock.refetch()}>Thử lại</button></div> : stock.data.content.length === 0 ? <div className="admin-empty"><strong>Chưa có SKU nào được nhập kho.</strong><p>Chọn “Chọn SKU & điều chỉnh” để khởi tạo tồn kho cho SKU từ Catalog.</p></div> : <div className="admin-table-wrap"><table className="admin-table"><thead><tr><th>SKU</th><th>On hand</th><th>Reserved</th><th>Available</th><th>Version</th><th>Cập nhật</th><th/></tr></thead><tbody>{stock.data.content.map((item) => <tr key={item.skuId}><td><code>{item.skuId}</code></td><td>{item.onHand}</td><td>{item.reserved}</td><td><span className={`admin-status ${item.available <= 10 ? "draft" : "active"}`}>{item.available}</span></td><td>{item.version}</td><td>{formatDateTime(item.updatedAt)}</td><td><Link className="admin-row-action" href={`/admin/inventory/${item.skuId}/ledger`}>Ledger</Link> · <Link className="admin-row-action" href={`/admin/inventory/adjust?skuId=${item.skuId}`}>Điều chỉnh</Link></td></tr>)}</tbody></table></div>}{stock.data && <nav className="admin-pagination"><span>{stock.data.totalElements} SKU</span><button disabled={page === 0} onClick={() => setPage(page - 1)}>← Trước</button><span>Trang {page + 1} / {Math.max(stock.data.totalPages, 1)}</span><button disabled={page + 1 >= stock.data.totalPages} onClick={() => setPage(page + 1)}>Sau →</button></nav>}</section></>;
}
