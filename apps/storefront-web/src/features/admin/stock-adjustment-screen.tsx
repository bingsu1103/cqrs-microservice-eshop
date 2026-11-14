"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useSearchParams } from "next/navigation";
import { useState } from "react";
import { z } from "zod";
import { catalogApi, catalogKeys } from "@/api/catalog/queries";
import { ApiError } from "@/api/core/problem";
import { inventoryApi, inventoryKeys } from "@/api/inventory/queries";
import { formatDateTime } from "@/lib/format";

export function StockAdjustmentScreen() {
  const search = useSearchParams();
  const queryClient = useQueryClient();
  const [skuId, setSkuId] = useState(search.get("skuId") ?? "");
  const [delta, setDelta] = useState(0);
  const [reason, setReason] = useState("");
  const valid = z.string().uuid().safeParse(skuId).success;
  const products = useQuery({
    queryKey: catalogKeys.adminProducts({ page: 0, size: 100, sort: "NAME_ASC" }),
    queryFn: () => catalogApi.adminListProducts({ page: 0, size: 100, sort: "NAME_ASC" }),
  });
  const skuOptions = products.data?.items.flatMap((product) => product.skus.map((sku) => ({
    id: sku.skuId,
    label: `${product.name} — ${sku.code}${Object.values(sku.optionValues).length ? ` — ${Object.values(sku.optionValues).join(" / ")}` : ""}`,
  }))) ?? [];
  const selectedIsLoaded = skuOptions.some((sku) => sku.id === skuId);
  const stock = useQuery({
    queryKey: inventoryKeys.availability(skuId),
    queryFn: () => inventoryApi.availability(skuId),
    enabled: valid,
    retry: false,
  });
  const newInventory = stock.error instanceof ApiError && stock.error.status === 404;
  const current = stock.data ?? (newInventory ? { onHand: 0, reserved: 0, available: 0 } : null);
  const projected = current ? current.onHand + delta : null;
  const adjust = useMutation({
    mutationFn: () => inventoryApi.adjust({ skuId, delta, reason: reason.trim() }),
    onSuccess: async () => {
      await Promise.all([
        stock.refetch(),
        queryClient.invalidateQueries({ queryKey: inventoryKeys.all }),
      ]);
    },
  });
  const allowed = valid && delta !== 0 && reason.trim().length >= 3
    && projected !== null && projected >= current!.reserved;

  return <><header className="admin-page-heading"><div><p>Kho hàng / Điều chỉnh</p><h1>Stock adjustment</h1><span>Chọn SKU theo sản phẩm và mã SKU; mọi thay đổi tạo một ledger entry bất biến.</span></div></header><div className="projection-grid"><section className="admin-form-card stock-form"><label>SKU<select value={skuId} onChange={(event) => { setSkuId(event.target.value); setDelta(0); }}><option value="">Chọn sản phẩm / SKU</option>{skuId && !selectedIsLoaded && <option value={skuId}>SKU hiện tại — {skuId}</option>}{skuOptions.map((sku) => <option value={sku.id} key={sku.id}>{sku.label}</option>)}</select><small>UUID được hệ thống sử dụng nội bộ; nhân viên chọn bằng tên sản phẩm và mã SKU.</small></label>{products.isPending && <div className="skeleton admin-table-skeleton"/>}{products.isError && <div className="admin-alert danger"><strong>Không tải được danh sách SKU từ Catalog.</strong></div>}{products.data && products.data.totalPages > 1 && <div className="admin-alert danger"><strong>Catalog có hơn 100 sản phẩm.</strong><p>Hãy dùng đường dẫn Điều chỉnh tại dòng tồn kho hoặc bổ sung API tìm SKU trước khi vận hành quy mô lớn.</p></div>}{stock.isPending && valid && <div className="skeleton admin-table-skeleton"/>}{stock.isError && !newInventory && <div className="admin-alert danger"><strong>Không đọc được tồn kho của SKU đã chọn.</strong><p>{stock.error.message}</p></div>}{newInventory && <div className="security-note"><strong>SKU chưa có bản ghi tồn kho</strong><p>Lần điều chỉnh đầu tiên sẽ khởi tạo tồn kho từ 0.</p></div>}{current && <div className="stock-current"><div><span>On hand</span><strong>{current.onHand}</strong></div><div><span>Reserved</span><strong>{current.reserved}</strong></div><div><span>Available</span><strong>{current.available}</strong></div></div>}<label>Delta<input type="number" step="1" value={delta} onChange={(event) => setDelta(Number(event.target.value))}/><small>Dùng số dương để nhập kho, số âm để giảm kho.</small></label>{current && <div className={`projected-stock ${projected! < current.reserved ? "invalid" : ""}`}><span>Projected on hand</span><strong>{projected}</strong><small>Projected available: {projected! - current.reserved}</small></div>}<label>Lý do<textarea rows={4} maxLength={500} value={reason} onChange={(event) => setReason(event.target.value)} placeholder="Nhập lý do điều chỉnh…"/></label>{delta <= -100 && <div className="admin-alert danger"><strong>Điều chỉnh âm lớn. Hãy kiểm tra lại số lượng.</strong></div>}<button className="button primary" disabled={!allowed || adjust.isPending} onClick={() => { if (delta > -100 || window.confirm("Xác nhận điều chỉnh âm lớn?")) adjust.mutate(); }}>{adjust.isPending ? "Đang ghi ledger…" : "Xác nhận điều chỉnh"}</button>{adjust.isError && <p className="inline-error">{adjust.error.message}</p>}</section><section className="admin-form-card"><h2>Biên nhận</h2>{adjust.data ? <dl className="adjustment-receipt"><div><dt>Ledger ID</dt><dd><code>{adjust.data.ledgerId}</code></dd></div><div><dt>Correlation ID</dt><dd><code>{adjust.data.correlationId}</code></dd></div><div><dt>Delta</dt><dd>{adjust.data.delta > 0 ? "+" : ""}{adjust.data.delta}</dd></div><div><dt>On hand sau</dt><dd>{adjust.data.onHand}</dd></div><div><dt>Available sau</dt><dd>{adjust.data.available}</dd></div><div><dt>Thời gian</dt><dd>{formatDateTime(adjust.data.occurredAt)}</dd></div></dl> : <div className="admin-empty">Biên nhận ledger sẽ xuất hiện sau khi điều chỉnh thành công.</div>}</section></div></>;
}
