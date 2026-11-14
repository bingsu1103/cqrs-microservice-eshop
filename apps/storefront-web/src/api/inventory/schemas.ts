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
export const stockAdjustmentSchema = z.object({ ledgerId: z.string().uuid(), skuId: z.string().uuid(), delta: z.number().int(), onHand: z.number().int().nonnegative(), reserved: z.number().int().nonnegative(), available: z.number().int(), correlationId: z.string().uuid(), occurredAt: z.string().datetime() });
export const stockLedgerSchema = z.object({ ledgerId: z.string().uuid(), skuId: z.string().uuid(), reservationId: z.string().uuid().nullable(), operation: z.enum(["ADJUST", "RESERVE", "RELEASE", "CONFIRM"]), deltaOnHand: z.number().int(), deltaReserved: z.number().int(), onHandAfter: z.number().int(), reservedAfter: z.number().int(), reason: z.string(), actorId: z.string(), correlationId: z.string().uuid(), occurredAt: z.string().datetime() });
export const reservationSchema = z.object({ reservationId: z.string().uuid(), orderId: z.string().uuid(), skuId: z.string().uuid(), quantity: z.number().int().positive(), status: z.enum(["ACTIVE", "RELEASED", "CONFIRMED"]), expiresAt: z.string().datetime(), onHand: z.number().int(), reserved: z.number().int(), available: z.number().int(), updatedAt: z.string().datetime() });
export const inventoryPageSchema = z.object({ content: z.array(inventoryAvailabilitySchema), page: z.number().int().nonnegative(), size: z.number().int().positive(), totalElements: z.number().int().nonnegative(), totalPages: z.number().int().nonnegative() });
export const inventoryBatchSchema = z.array(inventoryAvailabilitySchema);
export const reservationPageSchema = z.object({ content: z.array(reservationSchema), page: z.number().int().nonnegative(), size: z.number().int().positive(), totalElements: z.number().int().nonnegative(), totalPages: z.number().int().nonnegative() });
export type Reservation = z.infer<typeof reservationSchema>;
