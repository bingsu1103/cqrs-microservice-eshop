"use client";

import { useQuery } from "@tanstack/react-query";
import Link from "next/link";
import { useEffect, useId, useState } from "react";
import { catalogApi, catalogKeys } from "@/api/catalog/queries";
import { formatMoney } from "@/lib/format";

export function SearchAutocomplete() {
  const [value, setValue] = useState("");
  const [term, setTerm] = useState("");
  const [open, setOpen] = useState(false);
  const listId = useId();

  useEffect(() => {
    const timer = window.setTimeout(() => setTerm(value.trim()), 250);
    return () => window.clearTimeout(timer);
  }, [value]);

  const params = { keyword: term, page: 0, size: 5 } as const;
  const products = useQuery({
    queryKey: catalogKeys.productList(params),
    queryFn: () => catalogApi.listProducts(params),
    enabled: term.length >= 2,
    staleTime: 60_000,
  });

  return <form className="header-search search-autocomplete" action="/san-pham" role="search" onFocus={() => setOpen(true)} onBlur={(event) => { if (!event.currentTarget.contains(event.relatedTarget)) setOpen(false); }}>
    <label className="sr-only" htmlFor="site-search">Tìm kiếm sản phẩm</label>
    <input id="site-search" name="q" role="combobox" value={value} onChange={(event) => { setValue(event.target.value); setOpen(true); }} placeholder="Bạn đang tìm sản phẩm gì?" autoComplete="off" aria-autocomplete="list" aria-controls={listId} aria-expanded={open && term.length >= 2}/>
    <button type="submit" aria-label="Tìm kiếm">⌕</button>
    {open && term.length >= 2 && <div className="search-overlay" id={listId} role="listbox" aria-label="Gợi ý tìm kiếm">
      {products.isPending ? <div className="search-message" aria-busy="true">Đang tìm sản phẩm…</div>
        : products.isError ? <div className="search-message">Không thể tải gợi ý. Nhấn Enter để xem kết quả.</div>
        : products.data.items.length === 0 ? <div className="search-message">Không tìm thấy gợi ý phù hợp.</div>
        : products.data.items.map((product) => <Link href={`/san-pham/${product.slug}`} role="option" key={product.productId} onClick={() => setOpen(false)}><span className="search-thumb">TECH</span><span><strong>{product.name}</strong><small>{product.skus.length} lựa chọn</small></span><b>{formatMoney(product.minPrice)}</b></Link>)}
      <Link className="search-all" href={`/san-pham?q=${encodeURIComponent(term)}`} onClick={() => setOpen(false)}>Xem tất cả kết quả cho “{term}” →</Link>
    </div>}
  </form>;
}
