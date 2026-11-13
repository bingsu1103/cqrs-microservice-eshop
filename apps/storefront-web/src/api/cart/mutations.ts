import { apiRequest } from "@/api/core/client";
import { cartSchema } from "@/api/cart/schemas";

export const cartKeys = { all: ["cart"] as const, current: () => [...cartKeys.all, "current"] as const };

export const cartApi = {
  current: () => apiRequest({ path: "/api/v1/cart", schema: cartSchema }),
  addItem: (input: { productId: string; skuId: string; quantity: number }) => apiRequest({
    path: "/api/v1/cart/items", method: "POST", body: input, schema: cartSchema,
  }),
  updateItem: (input: { skuId: string; quantity: number }) => apiRequest({
    path: `/api/v1/cart/items/${encodeURIComponent(input.skuId)}`, method: "PUT", body: { quantity: input.quantity }, schema: cartSchema,
  }),
  removeItem: (skuId: string) => apiRequest({
    path: `/api/v1/cart/items/${encodeURIComponent(skuId)}`, method: "DELETE", schema: cartSchema,
  }),
};
