"use client";

import { useMutation } from "@tanstack/react-query";
import { useState } from "react";
import { catalogCommands } from "@/api/catalog/commands";

export function CatalogProjectionScreen() {
  const [reason, setReason] = useState("");
  const [confirmation, setConfirmation] = useState("");
  const rebuild = useMutation({ mutationFn: catalogCommands.rebuildProjection });
  return <><header className="admin-page-heading"><div><p>Catalog / Projection & Recovery</p><h1>Catalog projection</h1><span>Rebuild Mongo read model từ nguồn event PostgreSQL.</span></div></header><div className="projection-grid"><section className="admin-form-card"><h2>Phạm vi recovery</h2><div className="projection-note"><strong>Nguồn sự thật không bị thay đổi</strong><p>Thao tác chỉ xóa và dựng lại Mongo read model; event store PostgreSQL vẫn được giữ nguyên.</p></div><p>Chỉ thực hiện khi read model sai lệch hoặc cần phục hồi sau incident. Theo dõi service health và log tập trung trong Observability.</p></section><section className="admin-form-card destructive-card"><h2>Rebuild projection</h2><p>Trong thời gian rebuild, catalog query có thể trả dữ liệu chưa đầy đủ.</p><label>Lý do thực hiện<textarea rows={4} value={reason} onChange={(event) => setReason(event.target.value)} placeholder="Mô tả incident hoặc ticket…" /></label><label>Nhập <code>REBUILD CATALOG</code> để xác nhận<input value={confirmation} onChange={(event) => setConfirmation(event.target.value)} /></label><button className="button primary" disabled={reason.trim().length < 5 || confirmation !== "REBUILD CATALOG" || rebuild.isPending} onClick={() => rebuild.mutate()}>{rebuild.isPending ? "Đang replay events…" : "Rebuild projection"}</button>{rebuild.isSuccess && <div className="admin-alert success"><div><strong>Rebuild hoàn tất</strong><p>{rebuild.data.products} products · {rebuild.data.taxonomies} taxonomies · {rebuild.data.replayedEvents} events replayed</p></div></div>}{rebuild.isError && <div className="admin-alert danger"><div><strong>Rebuild thất bại</strong><p>{rebuild.error.message}</p></div></div>}</section></div></>;
}
