import { z } from "zod";

export const inventoryAvailabilitySchema = z.object({
  skuId: z.string().uuid(),
  onHand: z.number().int().nonnegative(),
  reserved: z.number().int().nonnegative(),
  available: z.number().int().nonnegative(),
  version: z.number().int().nonnegative(),
  updatedAt: z.string().datetime(),
});

export type InventoryAvailability = z.infer<typeof inventoryAvailabilitySchema>;
