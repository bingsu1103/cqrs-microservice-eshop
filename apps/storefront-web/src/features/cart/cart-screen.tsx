"use client";

import Link from "next/link";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { cartApi, cartKeys } from "@/api/cart/mutations";
import type { Cart } from "@/api/cart/schemas";
import { ApiError } from "@/api/core/problem";
import { formatMoney } from "@/lib/format";
import { EmptyState } from "@/components/ui/async-state";

export function CartScreen(){
 const queryClient=useQueryClient();
 const cart=useQuery({queryKey:cartKeys.current(),queryFn:cartApi.current});
 const sync=(next:Cart)=>queryClient.setQueryData(cartKeys.current(),next);
 const update=useMutation({mutationFn:cartApi.updateItem,onSuccess:sync});
 const remove=useMutation({mutationFn:cartApi.removeItem,onSuccess:sync});
 const clear=useMutation({mutationFn:cartApi.clear,onSuccess:()=>void queryClient.invalidateQueries({queryKey:cartKeys.current()})});
 const pendingSku=update.variables?.skuId??remove.variables;
 if(cart.isPending)return <CartSkeleton/>;
 if(cart.isError){const unauthenticated=cart.error instanceof ApiError&&cart.error.status===401;return <section className="cart-page container"><div className="cart-gate"><span aria-hidden="true">{unauthenticated?"♙":"!"}</span><h1>{unauthenticated?"Đăng nhập để xem giỏ hàng":"Chưa thể tải giỏ hàng"}</h1><p>{unauthenticated?"Giỏ hàng được lưu an toàn theo tài khoản của bạn.":"Dịch vụ giỏ hàng đang tạm thời không khả dụng."}</p>{unauthenticated?<Link className="button primary" href="/api/auth/login?returnTo=/gio-hang">Đăng nhập</Link>:<button className="button primary" onClick={()=>void cart.refetch()}>Thử lại</button>}</div></section>}
 if(cart.data.items.length===0)return <section className="cart-page container"><EmptyState title="Giỏ hàng đang trống" description="Khám phá sản phẩm phù hợp và quay lại đây khi bạn sẵn sàng."/><div className="empty-action"><Link className="button primary" href="/san-pham">Tiếp tục mua sắm</Link></div></section>;
 return <div className="cart-page container"><nav className="breadcrumb"><Link href="/">Trang chủ</Link><span>/</span><span>Giỏ hàng</span></nav><header className="cart-heading"><div><p className="eyebrow">Đơn hàng của bạn</p><h1>Giỏ hàng</h1></div><div className="cart-heading-actions"><p>{cart.data.totalQuantity} sản phẩm · Cập nhật tự động</p><button type="button" disabled={clear.isPending} onClick={()=>window.confirm("Xóa toàn bộ sản phẩm khỏi giỏ hàng?")&&clear.mutate()}>{clear.isPending?"Đang xóa…":"Xóa toàn bộ"}</button></div></header><div className="cart-layout"><section className="cart-items" aria-label="Sản phẩm trong giỏ">{cart.data.items.map(item=><article className={`cart-row ${pendingSku===item.skuId?"is-pending":""}`} key={item.skuId}><div className="cart-thumb">TECH</div><div className="cart-item-info"><h2>{item.productName}</h2><p>{Object.values(item.optionValues).join(" · ")}</p><code>{item.skuCode}</code><button type="button" onClick={()=>remove.mutate(item.skuId)} disabled={remove.isPending}>Xóa</button></div><div className="cart-unit"><span>Đơn giá</span><strong>{formatMoney(item.unitPrice)}</strong></div><div className="quantity-stepper"><button type="button" aria-label={`Giảm số lượng ${item.productName}`} disabled={item.quantity<=1||update.isPending} onClick={()=>update.mutate({skuId:item.skuId,quantity:item.quantity-1})}>−</button><output>{item.quantity}</output><button type="button" aria-label={`Tăng số lượng ${item.productName}`} disabled={item.quantity>=99||update.isPending} onClick={()=>update.mutate({skuId:item.skuId,quantity:item.quantity+1})}>+</button></div><strong className="cart-line-total">{formatMoney(item.lineTotal)}</strong></article>)}{(update.isError||remove.isError||clear.isError)&&<p className="inline-error" role="alert">Không thể cập nhật giỏ hàng. Vui lòng thử lại.</p>}</section><aside className="cart-summary"><h2>Tóm tắt đơn hàng</h2><dl><div><dt>Tạm tính ({cart.data.totalQuantity} sản phẩm)</dt><dd>{formatMoney(cart.data.subtotalAmount)}</dd></div><div><dt>Phí giao hàng</dt><dd>Tính ở bước tiếp theo</dd></div><div className="cart-total"><dt>Tổng dự kiến</dt><dd>{formatMoney(cart.data.subtotalAmount)}</dd></div></dl><Link className="button primary checkout-button" href="/checkout/kiem-tra">Tiến hành thanh toán</Link><Link className="continue-shopping" href="/san-pham">← Tiếp tục mua sắm</Link><p>Giỏ hàng được giữ đến {new Intl.DateTimeFormat("vi-VN",{hour:"2-digit",minute:"2-digit",day:"2-digit",month:"2-digit"}).format(new Date(cart.data.expiresAt))}. Tồn kho sẽ được kiểm tra lại trước khi tạo đơn.</p></aside></div></div>;
}

function CartSkeleton(){return <div className="cart-page container" aria-busy="true"><span className="skeleton detail-title-skeleton"/><div className="cart-layout"><div>{Array.from({length:3},(_,index)=><div className="skeleton cart-row-skeleton" key={index}/>)}</div><div className="skeleton cart-summary-skeleton"/></div></div>}
