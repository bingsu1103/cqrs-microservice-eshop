import { z } from "zod";

export const deliveryStatusSchema = z.enum(["PENDING", "SENT", "DEAD"]);
export const notificationDeliverySchema = z.object({ deliveryId: z.string().uuid(), eventType: z.string(), recipientEmail: z.string().email(), templateKey: z.string(), templateVersion: z.number().int().positive(), subject: z.string(), status: deliveryStatusSchema, attempts: z.number().int().nonnegative(), nextAttemptAt: z.string().datetime(), lastError: z.string().nullable(), createdAt: z.string().datetime(), sentAt: z.string().datetime().nullable(), version: z.number().int().nonnegative() });
export const notificationPageSchema = z.object({ content: z.array(notificationDeliverySchema), page: z.number().int().nonnegative(), size: z.number().int().positive(), totalElements: z.number().int().nonnegative(), totalPages: z.number().int().nonnegative() });
export const notificationStatsSchema = z.object({ pending: z.number().int().nonnegative(), sentLast24Hours: z.number().int().nonnegative(), dead: z.number().int().nonnegative() });
