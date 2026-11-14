"use client";

import Link from "next/link";
import Image from "next/image";
import { useMutation, useQuery } from "@tanstack/react-query";
import { useMemo, useRef, useState } from "react";
import { catalogCommands } from "@/api/catalog/commands";

type MediaDraft = { objectKey: string; altText: string; sortOrder: number; preview?: string; uploading?: boolean; error?: string };

export function ProductMediaScreen({ productId }: { productId: string }) {
  const fileInput = useRef<HTMLInputElement>(null);
  const product = useQuery({ queryKey: ["catalog", "admin", "product", productId, "media"], queryFn: () => catalogCommands.productById(productId) });
  const initial = useMemo<MediaDraft[]>(() => product.data?.media.slice().sort((a, b) => a.sortOrder - b.sortOrder) ?? [], [product.data]);
  const [override, setOverride] = useState<MediaDraft[] | null>(null);
  const media = override ?? initial;
  const save = useMutation({ mutationFn: () => catalogCommands.setMedia(productId, media.map((item, index) => ({ objectKey: item.objectKey, altText: item.altText.trim(), sortOrder: index }))), onSuccess: () => setOverride(media.map((item, index) => ({ ...item, sortOrder: index }))) });
  function update(index: number, patch: Partial<MediaDraft>) { setOverride(media.map((item, itemIndex) => itemIndex === index ? { ...item, ...patch } : item)); }
  function move(index: number, direction: -1 | 1) { const target = index + direction; if (target < 0 || target >= media.length) return; const next = [...media]; [next[index], next[target]] = [next[target], next[index]]; setOverride(next); }
  async function upload(file: File) {
    if (!file.type.startsWith("image/") || file.size > 10_485_760 || media.length >= 10) return;
    const preview = URL.createObjectURL(file); const placeholder: MediaDraft = { objectKey: `uploading-${crypto.randomUUID()}`, altText: file.name.replace(/\.[^.]+$/, ""), sortOrder: media.length, preview, uploading: true };
    setOverride([...media, placeholder]);
    try {
      const ticket = await catalogCommands.createUpload(productId, { contentType: file.type, contentLength: file.size });
      const response = await fetch(ticket.uploadUrl, { method: "PUT", headers: ticket.requiredHeaders, body: file });
      if (!response.ok) throw new Error("Storage từ chối upload");
      setOverride((current) => (current ?? []).map((item) => item.objectKey === placeholder.objectKey ? { ...item, objectKey: ticket.objectKey, uploading: false } : item));
    } catch (error) {
      setOverride((current) => (current ?? []).map((item) => item.objectKey === placeholder.objectKey ? { ...item, uploading: false, error: error instanceof Error ? error.message : "Upload thất bại" } : item));
    }
  }
  const invalid = media.some((item) => !item.altText.trim() || item.uploading || item.error);
  if (product.isError) return <div className="admin-alert danger"><div><strong>Không đọc được media hiện tại</strong><p>{product.error.message}</p></div></div>;
  return <><header className="admin-page-heading"><div><p>Catalog / Sản phẩm / Media</p><h1>Quản lý hình ảnh</h1><span>Tối đa 10 ảnh; alt text là bắt buộc cho accessibility.</span></div><div className="admin-form-actions"><Link className="button secondary" href={`/admin/catalog/products/${productId}/edit`}>Về sản phẩm</Link><button className="button primary" disabled={Boolean(invalid) || save.isPending || media.length === 0} onClick={() => save.mutate()}>{save.isPending ? "Đang lưu…" : "Lưu media"}</button></div></header>{product.isError && <div className="admin-alert danger"><div><strong>Không đọc được media hiện tại</strong><p>Admin detail endpoint cho product chưa active còn thiếu.</p></div></div>}<section className="admin-form-card"><input accept="image/*" hidden multiple ref={fileInput} type="file" onChange={(event) => { for (const file of Array.from(event.target.files ?? []).slice(0, 10 - media.length)) void upload(file); event.target.value = ""; }}/><button className="media-dropzone" disabled={media.length >= 10} onClick={() => fileInput.current?.click()} type="button"><span>↑</span><strong>Chọn ảnh để upload</strong><small>PNG, JPEG, WebP · tối đa 10 MB mỗi file · {media.length}/10 ảnh</small></button></section><section className="media-grid" aria-label="Danh sách media">{product.isPending && !override ? Array.from({ length: 4 }, (_, index) => <span className="skeleton media-card" key={index}/>) : media.map((item, index) => <article className="media-card" key={item.objectKey}><div className="media-preview">{item.preview ? <Image alt="Preview tạm thời" fill sizes="(max-width: 600px) 100vw, 33vw" src={item.preview} unoptimized/> : <span>TECH</span>}{index === 0 && <b>Ảnh chính</b>}{item.uploading && <em>Đang upload…</em>}{item.error && <em className="media-error">{item.error}</em>}</div><label>Alt text<input maxLength={200} value={item.altText} onChange={(event) => update(index, { altText: event.target.value })}/></label><div className="media-actions"><button disabled={index === 0} onClick={() => move(index, -1)} aria-label="Di chuyển ảnh sang trái">←</button><button disabled={index === media.length - 1} onClick={() => move(index, 1)} aria-label="Di chuyển ảnh sang phải">→</button><button className="danger-text" onClick={() => setOverride(media.filter((_, itemIndex) => itemIndex !== index))}>Xóa</button></div><code title={item.objectKey}>{item.objectKey}</code></article>)}</section>{save.isSuccess && <div className="admin-alert success"><div><strong>Đã lưu thứ tự và alt text</strong></div></div>}{save.isError && <div className="admin-alert danger"><div><strong>Không thể lưu media</strong><p>{save.error.message}</p></div></div>}</>;
}
