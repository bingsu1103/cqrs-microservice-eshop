"use client";

import Link from "next/link";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { catalogApi, catalogKeys } from "@/api/catalog/queries";
import type { Product } from "@/api/catalog/schemas";
import { inventoryApi, inventoryKeys } from "@/api/inventory/queries";
import { cartApi, cartKeys } from "@/api/cart/mutations";
import { ApiError } from "@/api/core/problem";
import { formatMoney } from "@/lib/format";

export function ProductDetailScreen({ slug }: { slug: string }) {
  const product = useQuery({ queryKey: catalogKeys.product(slug), queryFn: () => catalogApi.productBySlug(slug) });
  if (product.isPending) return <ProductDetailSkeleton/>;
  if (product.isError) return <section className="product-error container"><p className="eyebrow">Catalog</p><h1>Chưa thể tải sản phẩm</h1><p>Sản phẩm không tồn tại hoặc dịch vụ đang tạm thời gián đoạn.</p><button className="button primary" onClick={()=>void product.refetch()}>Thử lại</button></section>;
  return <ProductLoaded product={product.data}/>;
}

function ProductLoaded({ product }: { product: Product }) {
  const [skuId,setSkuId]=useState(product.skus[0]?.skuId ?? "");
  const [quantity,setQuantity]=useState(1);
  const queryClient=useQueryClient();
  const sku=product.skus.find(item=>item.skuId===skuId);
  const inventory=useQuery({queryKey:inventoryKeys.availability(skuId),queryFn:()=>inventoryApi.availability(skuId),enabled:Boolean(skuId),staleTime:5_000});
  const addItem=useMutation({mutationFn:cartApi.addItem,onSuccess:(cart)=>queryClient.setQueryData(cartKeys.current(),cart)});
  const available=inventory.data?.available ?? 0;
  const canBuy=Boolean(sku)&&inventory.isSuccess&&available>0&&product.status==="ACTIVE";
  return <div className="product-detail container">
    <nav className="breadcrumb" aria-label="Breadcrumb"><Link href="/">Trang chủ</Link><span>/</span><Link href="/san-pham">Sản phẩm</Link><span>/</span><span>{product.name}</span></nav>
    <div className="product-detail-grid">
      <section className="product-gallery" aria-label="Hình ảnh sản phẩm"><div className="product-main-image"><span>{product.name}</span></div><div className="thumbnail-row">{Array.from({length:Math.max(3,Math.min(product.media.length,5))},(_,index)=><button aria-label={`Xem ảnh ${index+1}`} className={index===0?"active":""} key={index}><span>TECH</span></button>)}</div></section>
      <section className="product-buy"><p className="eyebrow">Sản phẩm chính hãng</p><h1>{product.name}</h1><p className="product-lead">{product.description}</p><div className="detail-price">{sku?formatMoney(sku.priceAmount):`${formatMoney(product.minPrice)} – ${formatMoney(product.maxPrice)}`}</div>
        {product.skus.length>0&&<fieldset className="sku-picker"><legend>Chọn phiên bản</legend><div>{product.skus.map(item=><button type="button" className={item.skuId===skuId?"selected":""} aria-pressed={item.skuId===skuId} onClick={()=>{setSkuId(item.skuId);setQuantity(1)}} key={item.skuId}><strong>{Object.values(item.optionValues).join(" · ")||item.code}</strong><span>{formatMoney(item.priceAmount)}</span></button>)}</div></fieldset>}
        {sku&&<div className="sku-meta"><span>SKU: <code>{sku.code}</code></span>{inventory.isPending?<span>Đang kiểm tra tồn kho…</span>:inventory.isError?<span className="danger-text">Không thể kiểm tra tồn kho</span>:available>0?<span className="success-text">Còn {available} sản phẩm</span>:<span className="danger-text">Tạm hết hàng</span>}</div>}
        <div className="purchase-row"><div className="quantity-stepper" aria-label="Số lượng"><button type="button" onClick={()=>setQuantity(value=>Math.max(1,value-1))} disabled={quantity<=1}>−</button><output>{quantity}</output><button type="button" onClick={()=>setQuantity(value=>Math.min(Math.min(available,99),value+1))} disabled={!canBuy||quantity>=available}>+</button></div><button className="button primary add-cart" disabled={!canBuy||addItem.isPending} onClick={()=>sku&&addItem.mutate({productId:product.productId,skuId:sku.skuId,quantity})}>{addItem.isPending?"Đang thêm…":"Thêm vào giỏ"}</button></div>
        {addItem.isSuccess&&<p className="inline-success" role="status">Đã thêm sản phẩm vào giỏ hàng.</p>}{addItem.isError&&<p className="inline-error" role="alert">{addItem.error instanceof ApiError&&addItem.error.status===401?<><Link href={`/api/auth/login?returnTo=${encodeURIComponent(`/san-pham/${product.slug}`)}`}>Đăng nhập</Link> để thêm vào giỏ.</>:addItem.error.message}</p>}
        <div className="reassurance"><span>✓ Bảo hành chính hãng</span><span>▦ Tồn kho cập nhật</span><span>⌁ Thanh toán bảo mật</span></div>
      </section>
    </div>
    <section className="product-information"><h2>Thông tin sản phẩm</h2><div className="product-info-grid"><p>{product.description}</p><dl>{Object.entries(product.attributes).map(([key,value])=><div key={key}><dt>{key}</dt><dd>{value}</dd></div>)}</dl></div></section>
  </div>;
}

function ProductDetailSkeleton(){return <div className="product-detail container" aria-busy="true"><div className="product-detail-grid"><div className="skeleton product-detail-image-skeleton"/><div><span className="skeleton skeleton-line short"/><span className="skeleton detail-title-skeleton"/><span className="skeleton skeleton-line"/><span className="skeleton detail-button-skeleton"/></div></div></div>}
