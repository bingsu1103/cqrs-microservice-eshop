import { apiRequest } from "@/api/core/client";
import { cartSchema, cartValidationSchema } from "@/api/cart/schemas";
import { z } from "zod";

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
  clear: () => apiRequest({ path: "/api/v1/cart", method: "DELETE", schema: z.undefined() }),
  validate: () => apiRequest({ path: "/api/v1/cart/validate", method: "POST", schema: cartValidationSchema }),
};
