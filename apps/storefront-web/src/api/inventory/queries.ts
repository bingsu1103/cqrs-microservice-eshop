import { apiRequest } from "@/api/core/client";
import { inventoryAvailabilitySchema, reservationSchema, stockAdjustmentSchema, stockLedgerSchema } from "@/api/inventory/schemas";
import { z } from "zod";

export const inventoryKeys = {
  all: ["inventory"] as const,
  availability: (skuId: string) => [...inventoryKeys.all, "availability", skuId] as const,
};

export const inventoryApi = {
  availability: (skuId: string) => apiRequest({
    path: `/api/v1/inventory/skus/${encodeURIComponent(skuId)}/availability`,
    schema: inventoryAvailabilitySchema,
  }),
  ledger: (skuId: string) => apiRequest({ path: `/api/v1/admin/inventory/skus/${encodeURIComponent(skuId)}/ledger`, search: { size: 50 }, schema: z.array(stockLedgerSchema) }),
  adjust: (input: { skuId: string; delta: number; reason: string }) => apiRequest({ path: "/api/v1/admin/inventory/adjustments", method: "POST", body: input, schema: stockAdjustmentSchema }),
  reservation: (orderId: string, skuId: string) => apiRequest({ path: `/api/v1/inventory/reservations/${encodeURIComponent(orderId)}/${encodeURIComponent(skuId)}`, schema: reservationSchema }),
  releaseReservation: (orderId: string, skuId: string, reason: string) => apiRequest({ path: `/api/v1/inventory/reservations/${encodeURIComponent(orderId)}/${encodeURIComponent(skuId)}/release`, method: "POST", body: { reason }, schema: reservationSchema }),
};
