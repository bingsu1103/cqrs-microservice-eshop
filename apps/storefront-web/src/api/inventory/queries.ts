import { apiRequest } from "@/api/core/client";
import { inventoryAvailabilitySchema } from "@/api/inventory/schemas";

export const inventoryKeys = {
  all: ["inventory"] as const,
  availability: (skuId: string) => [...inventoryKeys.all, "availability", skuId] as const,
};

export const inventoryApi = {
  availability: (skuId: string) => apiRequest({
    path: `/api/v1/inventory/skus/${encodeURIComponent(skuId)}/availability`,
    schema: inventoryAvailabilitySchema,
  }),
};
