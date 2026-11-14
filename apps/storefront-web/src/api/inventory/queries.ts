import { apiRequest } from "@/api/core/client";
import { inventoryAvailabilitySchema, inventoryBatchSchema, inventoryPageSchema, reservationPageSchema, reservationSchema, stockAdjustmentSchema, stockLedgerSchema } from "@/api/inventory/schemas";
import { z } from "zod";

const INVENTORY_BATCH_SIZE = 100;

export function chunkSkuIds(skuIds: string[]): string[][] {
  const chunks: string[][] = [];
  for (let index = 0; index < skuIds.length; index += INVENTORY_BATCH_SIZE) {
    chunks.push(skuIds.slice(index, index + INVENTORY_BATCH_SIZE));
  }
  return chunks;
}

export const inventoryKeys = {
  all: ["inventory"] as const,
  availability: (skuId: string) => [...inventoryKeys.all, "availability", skuId] as const,
  adminList: (params: Record<string, string | number | boolean | undefined>) => [...inventoryKeys.all, "admin-list", params] as const,
  adminBatch: (skuIds: string[]) => [...inventoryKeys.all, "admin-batch", skuIds] as const,
  reservations: (params: Record<string, string | number | undefined>) => [...inventoryKeys.all, "reservations", params] as const,
};

export const inventoryApi = {
  availability: (skuId: string) => apiRequest({
    path: `/api/v1/inventory/skus/${encodeURIComponent(skuId)}/availability`,
    schema: inventoryAvailabilitySchema,
  }),
  adminList: (params: { skuId?: string; lowStock?: boolean; threshold?: number; page?: number; size?: number }) => apiRequest({ path: "/api/v1/admin/inventory/skus", search: params, schema: inventoryPageSchema }),
  adminBatch: async (skuIds: string[]) => (await Promise.all(chunkSkuIds(skuIds).map((chunk) => apiRequest({
    path: "/api/v1/admin/inventory/skus/batch",
    search: { skuIds: chunk.join(",") },
    schema: inventoryBatchSchema,
  })))).flat(),
  adminReservations: (params: { status?: string; orderId?: string; skuId?: string; expiresBefore?: string; page?: number; size?: number }) => apiRequest({ path: "/api/v1/admin/inventory/reservations", search: params, schema: reservationPageSchema }),
  ledger: (skuId: string) => apiRequest({ path: `/api/v1/admin/inventory/skus/${encodeURIComponent(skuId)}/ledger`, search: { size: 50 }, schema: z.array(stockLedgerSchema) }),
  adjust: (input: { skuId: string; delta: number; reason: string }) => apiRequest({ path: "/api/v1/admin/inventory/adjustments", method: "POST", body: input, schema: stockAdjustmentSchema }),
  reservation: (orderId: string, skuId: string) => apiRequest({ path: `/api/v1/inventory/reservations/${encodeURIComponent(orderId)}/${encodeURIComponent(skuId)}`, schema: reservationSchema }),
  releaseReservation: (orderId: string, skuId: string, reason: string) => apiRequest({ path: `/api/v1/admin/inventory/reservations/${encodeURIComponent(orderId)}/${encodeURIComponent(skuId)}/release`, method: "POST", body: { reason }, schema: reservationSchema }),
};
