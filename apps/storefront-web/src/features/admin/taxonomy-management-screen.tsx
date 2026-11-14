"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { catalogApi, catalogKeys } from "@/api/catalog/queries";
import { catalogCommands } from "@/api/catalog/commands";
import type { Taxonomy } from "@/api/catalog/schemas";
import { formatDateTime } from "@/lib/format";

export function TaxonomyManagementScreen({ kind }: { kind: "brands" | "categories" }) {
  const client = useQueryClient();
  const [query, setQuery] = useState("");
  const [editing, setEditing] = useState<Taxonomy | "new" | null>(null);
  const [name, setName] = useState("");
  const [slug, setSlug] = useState("");
  const key = catalogKeys.adminTaxonomies(kind);
  const list = useQuery({ queryKey: key, queryFn: () => catalogApi.adminTaxonomies(kind) });
  const save = useMutation({
    mutationFn: () => editing === "new" ? catalogCommands.createTaxonomy(kind, { name: name.trim(), slug: slug.trim() }) : catalogCommands.updateTaxonomy(kind, editing!.id, name.trim()),
    onSuccess: () => { setEditing(null); void client.invalidateQueries({ queryKey: key }); },
  });
  const status = useMutation({
    mutationFn: ({ item, next }: { item: Taxonomy; next: "ACTIVE" | "ARCHIVED" }) => catalogCommands.changeTaxonomyStatus(kind, item.id, next),
    onSuccess: () => void client.invalidateQueries({ queryKey: key }),
  });
  const label = kind === "brands" ? "Brand" : "Category";
  const filtered = list.data?.filter((item) => item.name.toLocaleLowerCase("vi-VN").includes(query.toLocaleLowerCase("vi-VN"))) ?? [];

  function open(item: Taxonomy | "new") {
    setEditing(item);
    setName(item === "new" ? "" : item.name);
    setSlug(item === "new" ? "" : item.slug);
  }

  return <>
    <header className="admin-page-heading"><div><p>Catalog / {label}</p><h1>Quản lý {label}</h1><span>{kind === "categories" ? "Danh sách phẳng theo schema hiện tại; không có category tree." : "Quản lý nhận diện và trạng thái thương hiệu."}</span></div><button className="button primary" onClick={() => open("new")}>+ Tạo {label.toLocaleLowerCase("vi-VN")}</button></header>
    <section className="admin-panel">
      <div className="admin-list-toolbar"><form onSubmit={(event) => event.preventDefault()}><input value={query} onChange={(event) => setQuery(event.target.value)} placeholder={`Tìm ${label.toLocaleLowerCase("vi-VN")}…`} /></form></div>
      {list.isPending ? <div className="skeleton admin-table-skeleton" /> : list.isError ? <div className="admin-alert danger"><strong>Không thể tải dữ liệu taxonomy.</strong><button className="button secondary" onClick={() => void list.refetch()}>Thử lại</button></div> : filtered.length === 0 ? <div className="admin-empty">Không có dữ liệu phù hợp.</div> : <div className="admin-table-wrap"><table className="admin-table"><thead><tr><th>Tên</th><th>Slug</th><th>Trạng thái</th><th>Cập nhật</th><th /></tr></thead><tbody>{filtered.map((item) => <tr key={item.id}><td><strong>{item.name}</strong></td><td><code>{item.slug}</code></td><td><span className={`admin-status ${item.status.toLowerCase()}`}>{item.status}</span></td><td>{formatDateTime(item.updatedAt)}</td><td><div className="taxonomy-actions"><button onClick={() => open(item)}>Sửa</button><button disabled={status.isPending} onClick={() => { const next = item.status === "ACTIVE" ? "ARCHIVED" : "ACTIVE"; if (window.confirm(`${next === "ARCHIVED" ? "Archive" : "Activate"} ${item.name}?`)) status.mutate({ item, next }); }}>{item.status === "ACTIVE" ? "Archive" : "Activate"}</button></div></td></tr>)}</tbody></table></div>}
    </section>
    {editing && <div className="admin-modal-backdrop" role="presentation" onMouseDown={() => setEditing(null)}><section className="admin-drawer" role="dialog" aria-modal="true" aria-labelledby="taxonomy-title" onMouseDown={(event) => event.stopPropagation()}><div><h2 id="taxonomy-title">{editing === "new" ? `Tạo ${label}` : `Sửa ${label}`}</h2><button aria-label="Đóng" onClick={() => setEditing(null)}>×</button></div><label>Tên<input value={name} maxLength={120} onChange={(event) => setName(event.target.value)} /></label><label>Slug<input value={slug} maxLength={120} readOnly={editing !== "new"} onChange={(event) => setSlug(event.target.value)} /><small>{editing !== "new" ? "Slug không thể thay đổi sau khi tạo." : "Chữ thường, số và dấu gạch ngang."}</small></label>{save.isError && <p className="inline-error">{save.error.message}</p>}<footer><button className="button secondary" onClick={() => setEditing(null)}>Hủy</button><button className="button primary" disabled={!name.trim() || (editing === "new" && !/^[a-z0-9]+(?:-[a-z0-9]+)*$/.test(slug)) || save.isPending} onClick={() => save.mutate()}>{save.isPending ? "Đang lưu…" : "Lưu"}</button></footer></section></div>}
  </>;
}
