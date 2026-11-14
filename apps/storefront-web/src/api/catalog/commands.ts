import { z } from "zod";
import { apiRequest } from "@/api/core/client";
import { productSchema } from "@/api/catalog/schemas";

export const productFormSchema = z.object({
  name: z.string().trim().min(2, "Nhập tên sản phẩm").max(200),
  slug: z.string().trim().regex(/^[a-z0-9]+(?:-[a-z0-9]+)*$/, "Slug chỉ gồm chữ thường, số và dấu gạch ngang"),
  description: z.string().max(10_000),
  brandId: z.string().uuid("Chọn brand"),
  categoryId: z.string().uuid("Chọn category"),
  attributes: z.array(z.object({ key: z.string().trim().max(80), value: z.string().trim().max(500) })).max(50),
  skus: z.array(z.object({ skuId: z.string().uuid().optional(), code: z.string().trim().min(1).max(80), optionName: z.string().trim().max(80), optionValue: z.string().trim().max(200), priceAmount: z.number().int().nonnegative() })).min(1).max(100),
});

export type ProductFormValues = z.infer<typeof productFormSchema>;
const commandResponseSchema = z.object({ productId: z.string().uuid() });
const uploadResponseSchema = z.object({ objectKey: z.string(), uploadUrl: z.string().url(), requiredHeaders: z.record(z.string(), z.string()), expiresAt: z.string().datetime() });
const rebuildResponseSchema = z.object({ products: z.number().int().nonnegative(), taxonomies: z.number().int().nonnegative(), replayedEvents: z.number().int().nonnegative() });

function attributes(values: ProductFormValues) { return Object.fromEntries(values.attributes.filter((item) => item.key).map((item) => [item.key, item.value])); }
function skuValues(values: ProductFormValues) { return values.skus.map((sku) => ({ ...(sku.skuId ? { skuId: sku.skuId } : {}), code: sku.code, optionValues: sku.optionName ? { [sku.optionName]: sku.optionValue } : {}, priceAmount: sku.priceAmount })); }

export const catalogCommands = {
  createProduct: (values: ProductFormValues) => apiRequest({ path: "/api/v1/admin/products", method: "POST", body: { name: values.name, slug: values.slug, description: values.description, brandId: values.brandId, categoryId: values.categoryId, attributes: attributes(values), skus: skuValues(values) }, schema: commandResponseSchema }),
  updateProduct: (id: string, values: ProductFormValues) => apiRequest({ path: `/api/v1/admin/products/${encodeURIComponent(id)}`, method: "PUT", body: { name: values.name, description: values.description, brandId: values.brandId, categoryId: values.categoryId, attributes: attributes(values), skus: skuValues(values) }, schema: commandResponseSchema }),
  changeProductStatus: (id: string, status: "ACTIVE" | "ARCHIVED") => apiRequest({ path: `/api/v1/admin/products/${encodeURIComponent(id)}/status`, method: "PATCH", body: { status }, schema: commandResponseSchema }),
  productById: (id: string) => apiRequest({ path: `/api/v1/admin/catalog/products/${encodeURIComponent(id)}`, schema: productSchema }),
  createUpload: (id: string, input: { contentType: string; contentLength: number }) => apiRequest({ path: `/api/v1/admin/products/${encodeURIComponent(id)}/media/upload-url`, method: "POST", body: input, schema: uploadResponseSchema }),
  setMedia: (id: string, media: Array<{ objectKey: string; altText: string; sortOrder: number }>) => apiRequest({ path: `/api/v1/admin/products/${encodeURIComponent(id)}/media`, method: "PUT", body: { media }, schema: commandResponseSchema }),
  createTaxonomy: (kind: "brands" | "categories", input: { name: string; slug: string }) => apiRequest({ path: `/api/v1/admin/${kind}`, method: "POST", body: input, schema: commandResponseSchema }),
  updateTaxonomy: (kind: "brands" | "categories", id: string, name: string) => apiRequest({ path: `/api/v1/admin/${kind}/${encodeURIComponent(id)}`, method: "PUT", body: { name }, schema: commandResponseSchema }),
  changeTaxonomyStatus: (kind: "brands" | "categories", id: string, status: "DRAFT" | "ACTIVE" | "ARCHIVED") => apiRequest({ path: `/api/v1/admin/${kind}/${encodeURIComponent(id)}/status`, method: "PATCH", body: { status }, schema: commandResponseSchema }),
  rebuildProjection: () => apiRequest({ path: "/api/v1/admin/catalog/projections/rebuild", method: "POST", schema: rebuildResponseSchema, timeoutMs: 60_000 }),
};
