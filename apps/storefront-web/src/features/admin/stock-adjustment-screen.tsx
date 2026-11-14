"use client";

import Link from "next/link";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useSearchParams } from "next/navigation";
import { useState } from "react";
import { z } from "zod";
import { ApiError } from "@/api/core/problem";
import { inventoryApi, inventoryKeys } from "@/api/inventory/queries";
import { formatDateTime } from "@/lib/format";

export function StockAdjustmentScreen() {
  const search = useSearchParams();
  const queryClient = useQueryClient();
  const skuId = search.get("skuId") ?? "";
  const label = search.get("label")?.slice(0, 180) ?? "SKU đã chọn";
  const [delta, setDelta] = useState(0);
  const [reason, setReason] = useState("");
  const valid = z.string().uuid().safeParse(skuId).success;
  const stock = useQuery({ queryKey: inventoryKeys.availability(skuId), queryFn: () => inventoryApi.availability(skuId), enabled: valid, retry: false });
  const newInventory = stock.error instanceof ApiError && stock.error.status === 404;
  const current = stock.data ?? (newInventory ? { onHand: 0, reserved: 0, available: 0 } : null);
  const projected = current ? current.onHand + delta : null;
  const adjust = useMutation({
    mutationFn: () => inventoryApi.adjust({ skuId, delta, reason: reason.trim() }),
    onSuccess: async () => {
      await Promise.all([stock.refetch(), queryClient.invalidateQueries({ queryKey: inventoryKeys.all })]);
    },
  });
  const allowed = valid && delta !== 0 && reason.trim().length >= 3 && projected !== null && projected >= current!.reserved;

  if (!valid) return <><header className="admin-page-heading"><div><p>Kho hàng / Điều chỉnh</p><h1>Chọn SKU cần điều chỉnh</h1><span>Điều chỉnh tồn kho phải bắt đầu từ một dòng SKU để tránh nhập nhầm UUID.</span></div></header><section className="admin-form-card integration-gap"><span>SKU</span><h2>Chưa chọn SKU hợp lệ</h2><p>Quay lại bảng Inventory, tìm theo tên sản phẩm hoặc mã SKU rồi bấm “Điều chỉnh”.</p><Link className="button primary" href="/admin/inventory">Mở bảng Inventory</Link></section></>;

  return <><header className="admin-page-heading"><div><p>Kho hàng / Điều chỉnh</p><h1>Stock adjustment</h1><span>Mọi thay đổi tạo một ledger entry bất biến và có người thực hiện.</span></div><Link className="button secondary" href="/admin/inventory">← Chọn SKU khác</Link></header><div className="projection-grid"><section className="admin-form-card stock-form"><div className="selected-stock-sku"><span>SKU đang điều chỉnh</span><strong>{label}</strong><code>{skuId}</code></div>{stock.isPending && <div className="skeleton admin-table-skeleton"/>}{stock.isError && !newInventory && <div className="admin-alert danger"><strong>Không đọc được tồn kho của SKU đã chọn.</strong><p>{stock.error.message}</p></div>}{newInventory && <div className="security-note"><strong>SKU chưa có bản ghi tồn kho</strong><p>Lần điều chỉnh đầu tiên sẽ khởi tạo tồn kho từ 0.</p></div>}{current && <div className="stock-current"><div><span>On hand</span><strong>{current.onHand}</strong></div><div><span>Reserved</span><strong>{current.reserved}</strong></div><div><span>Available</span><strong>{current.available}</strong></div></div>}<label>Delta<input type="number" step="1" value={delta} onChange={(event) => setDelta(Number(event.target.value))}/><small>Dùng số dương để nhập kho, số âm để giảm kho.</small></label>{current && <div className={`projected-stock ${projected! < current.reserved ? "invalid" : ""}`}><span>Projected on hand</span><strong>{projected}</strong><small>Projected available: {projected! - current.reserved}</small></div>}<label>Lý do<textarea rows={4} maxLength={500} value={reason} onChange={(event) => setReason(event.target.value)} placeholder="Ví dụ: nhập hàng PO-2026-001, kiểm kê lệch…"/></label>{delta <= -100 && <div className="admin-alert danger"><strong>Điều chỉnh âm lớn. Hãy kiểm tra lại số lượng.</strong></div>}<button className="button primary" disabled={!allowed || adjust.isPending} onClick={() => { if (delta > -100 || window.confirm("Xác nhận điều chỉnh âm lớn?")) adjust.mutate(); }}>{adjust.isPending ? "Đang ghi ledger…" : "Xác nhận điều chỉnh"}</button>{adjust.isError && <p className="inline-error">{adjust.error.message}</p>}</section><section className="admin-form-card"><h2>Biên nhận</h2>{adjust.data ? <dl className="adjustment-receipt"><div><dt>Ledger ID</dt><dd><code>{adjust.data.ledgerId}</code></dd></div><div><dt>Correlation ID</dt><dd><code>{adjust.data.correlationId}</code></dd></div><div><dt>Delta</dt><dd>{adjust.data.delta > 0 ? "+" : ""}{adjust.data.delta}</dd></div><div><dt>On hand sau</dt><dd>{adjust.data.onHand}</dd></div><div><dt>Available sau</dt><dd>{adjust.data.available}</dd></div><div><dt>Thời gian</dt><dd>{formatDateTime(adjust.data.occurredAt)}</dd></div></dl> : <div className="admin-empty">Biên nhận ledger sẽ xuất hiện sau khi điều chỉnh thành công.</div>}</section></div></>;
}
