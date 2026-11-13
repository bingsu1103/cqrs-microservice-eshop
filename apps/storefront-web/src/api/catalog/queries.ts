import { apiRequest } from "@/api/core/client";
import { productPageSchema, productSchema, taxonomySchema } from "@/api/catalog/schemas";
import { z } from "zod";

export type ProductListParams = {
  status?: "DRAFT" | "ACTIVE" | "ARCHIVED";
  brandId?: string;
  categoryId?: string;
  minPrice?: number;
  maxPrice?: number;
  keyword?: string;
  page?: number;
  size?: number;
  sort?: "UPDATED_DESC" | "PRICE_ASC" | "PRICE_DESC" | "NAME_ASC";
};

export const catalogKeys = {
  all: ["catalog"] as const,
  products: () => [...catalogKeys.all, "products"] as const,
  productList: (params: ProductListParams) => [...catalogKeys.products(), "list", params] as const,
  product: (slug: string) => [...catalogKeys.products(), "detail", slug] as const,
  brands: () => [...catalogKeys.all, "brands"] as const,
  categories: () => [...catalogKeys.all, "categories"] as const,
  adminTaxonomies: (kind: "brands" | "categories") => [...catalogKeys.all, "admin", kind] as const,
  taxonomy: (kind: "brands" | "categories", slug: string) => [...catalogKeys.all, kind, slug] as const,
  adminProducts: (params: ProductListParams) => [...catalogKeys.all, "admin", "products", params] as const,
};

export const catalogApi = {
  listProducts: (params: ProductListParams = {}) => apiRequest({
    path: "/api/v1/catalog/products",
    search: params,
    schema: productPageSchema,
  }),
  productBySlug: (slug: string) => apiRequest({
    path: `/api/v1/catalog/products/by-slug/${encodeURIComponent(slug)}`,
    schema: productSchema,
  }),
  brands: () => apiRequest({ path: "/api/v1/catalog/brands", schema: z.array(taxonomySchema) }),
  categories: () => apiRequest({ path: "/api/v1/catalog/categories", schema: z.array(taxonomySchema) }),
  adminTaxonomies: (kind: "brands" | "categories") => apiRequest({ path: `/api/v1/admin/${kind}`, schema: z.array(taxonomySchema) }),
  taxonomy: (kind: "brands" | "categories", slug: string) => apiRequest({
    path: `/api/v1/catalog/${kind}/${encodeURIComponent(slug)}`,
    schema: taxonomySchema,
  }),
  adminListProducts: (params: ProductListParams = {}) => apiRequest({
    path: "/api/v1/admin/catalog/products",
    search: params,
    schema: productPageSchema,
  }),
};
