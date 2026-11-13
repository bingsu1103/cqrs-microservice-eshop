import { apiRequest } from "@/api/core/client";
import { cartSchema } from "@/api/cart/schemas";

export const cartKeys = { all: ["cart"] as const, current: () => [...cartKeys.all, "current"] as const };

export const cartApi = {
  addItem: (input: { productId: string; skuId: string; quantity: number }) => apiRequest({
    path: "/api/v1/cart/items", method: "POST", body: input, schema: cartSchema,
  }),
};
