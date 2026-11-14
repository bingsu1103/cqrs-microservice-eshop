"use client";

import Link from "next/link";
import { useQuery } from "@tanstack/react-query";
import { cartApi, cartKeys } from "@/api/cart/mutations";
import { cartBadgeCount } from "@/lib/cart-badge";

export function CartBadgeLink() {
  const cart = useQuery({
    queryKey: cartKeys.current(),
    queryFn: cartApi.current,
    staleTime: 30_000,
    retry: false,
  });
  return <Link className="cart-link" href="/gio-hang">Giỏ hàng <span>{cartBadgeCount(cart.data)}</span></Link>;
}
