import { z } from "zod";

const optionalUuid = z.string().uuid().optional().catch(undefined);
const optionalMoney = z.coerce.number().int().nonnegative().optional().catch(undefined);

export const catalogSearchSchema = z.object({
  q: z.string().trim().max(100).optional().catch(undefined),
  brandId: optionalUuid,
  categoryId: optionalUuid,
  minPrice: optionalMoney,
  maxPrice: optionalMoney,
  page: z.coerce.number().int().nonnegative().default(0).catch(0),
  sort: z.enum(["UPDATED_DESC", "PRICE_ASC", "PRICE_DESC", "NAME_ASC"]).default("UPDATED_DESC").catch("UPDATED_DESC"),
});

export type CatalogSearch = z.infer<typeof catalogSearchSchema>;
