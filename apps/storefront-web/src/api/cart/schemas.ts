import { z } from "zod";

export const cartItemSchema = z.object({
  productId: z.string().uuid(), skuId: z.string().uuid(), productName: z.string(), skuCode: z.string(),
  optionValues: z.record(z.string(), z.string()), unitPrice: z.number().int().nonnegative(), currency: z.literal("VND"),
  imageObjectKey: z.string(), quantity: z.number().int().min(1).max(99), lineTotal: z.number().int().nonnegative(), catalogVersion: z.number().int().nonnegative(),
});

export const cartSchema = z.object({
  items: z.array(cartItemSchema), distinctItems: z.number().int().nonnegative(), totalQuantity: z.number().int().nonnegative(),
  subtotalAmount: z.number().int().nonnegative(), currency: z.literal("VND"), version: z.number().int().nonnegative(),
  updatedAt: z.string().datetime(), expiresAt: z.string().datetime(),
});

export type Cart = z.infer<typeof cartSchema>;

export const cartValidationSchema = z.object({
  valid: z.boolean(),
  cart: cartSchema,
  issues: z.array(z.object({
    productId: z.string().uuid().nullable(),
    skuId: z.string().uuid().nullable(),
    code: z.enum(["EMPTY_CART","PRODUCT_UNAVAILABLE","SKU_UNAVAILABLE","PRICE_CHANGED","INSUFFICIENT_STOCK","DOWNSTREAM_UNAVAILABLE"]),
    detail: z.string(),
  })),
  validatedAt: z.string().datetime(),
});

export type CartValidation = z.infer<typeof cartValidationSchema>;
