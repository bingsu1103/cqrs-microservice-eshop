import { z } from "zod";

const uuid = z.string().uuid();
const money = z.number().int().nonnegative();

export const productSkuSchema = z.object({
  skuId: uuid,
  code: z.string().min(1),
  optionValues: z.record(z.string(), z.string()),
  priceAmount: money,
  currency: z.literal("VND"),
});

export const productMediaSchema = z.object({
  objectKey: z.string().min(1),
  altText: z.string(),
  sortOrder: z.number().int().nonnegative(),
});

export const productSchema = z.object({
  productId: uuid,
  name: z.string().min(1),
  slug: z.string().min(1),
  description: z.string(),
  brandId: uuid,
  categoryId: uuid,
  attributes: z.record(z.string(), z.string()),
  status: z.enum(["DRAFT", "ACTIVE", "ARCHIVED"]),
  skus: z.array(productSkuSchema),
  media: z.array(productMediaSchema),
  minPrice: money,
  maxPrice: money,
  version: z.number().int().nonnegative(),
  updatedAt: z.string().datetime(),
});

export const productPageSchema = z.object({
  items: z.array(productSchema),
  page: z.number().int().nonnegative(),
  size: z.number().int().positive(),
  totalElements: z.number().int().nonnegative(),
  totalPages: z.number().int().nonnegative(),
});

export const taxonomySchema = z.object({
  id: uuid,
  type: z.enum(["BRAND", "CATEGORY"]),
  name: z.string().min(1),
  slug: z.string().min(1),
  status: z.enum(["DRAFT", "ACTIVE", "ARCHIVED"]),
  updatedAt: z.string().datetime(),
});

export type Product = z.infer<typeof productSchema>;
export type ProductPage = z.infer<typeof productPageSchema>;
export type Taxonomy = z.infer<typeof taxonomySchema>;
