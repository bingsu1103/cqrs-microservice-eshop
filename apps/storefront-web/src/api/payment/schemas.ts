import { z } from "zod";

export const refundRequestSchema = z.object({
  amount: z.number().int("Số tiền phải là số nguyên").positive("Số tiền phải lớn hơn 0"),
  reason: z.string().trim().min(3, "Nhập lý do hoàn tiền").max(255, "Tối đa 255 ký tự"),
});

export const refundResponseSchema = z.object({
  refundId: z.string().uuid(), paymentId: z.string().uuid(), amount: z.number().int().positive(),
  status: z.string(), providerRefundId: z.string().nullable(), responseCode: z.string().nullable(),
});

export const providerQueryResponseSchema = z.object({
  responseId: z.string(), responseCode: z.string(), message: z.string(), transactionStatus: z.string(),
  transactionNo: z.string(), transactionType: z.string(),
});

export type RefundRequest = z.infer<typeof refundRequestSchema>;
