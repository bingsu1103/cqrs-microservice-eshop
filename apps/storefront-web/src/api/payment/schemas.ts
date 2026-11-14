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

export const paymentStatusSchema = z.enum(["PENDING", "SUCCEEDED", "FAILED", "CANCELLED", "REFUND_PENDING", "REFUNDED"]);
export const paymentSummarySchema = z.object({ paymentId: z.string().uuid(), orderId: z.string().uuid(), provider: z.string(), providerTxnRef: z.string(), providerPaymentId: z.string().nullable(), amount: z.number().int().positive(), currency: z.string().length(3), status: paymentStatusSchema, failureCode: z.string().nullable(), createdAt: z.string().datetime(), updatedAt: z.string().datetime() });
export const refundDetailSchema = z.object({ refundId: z.string().uuid(), amount: z.number().int().positive(), status: z.enum(["PENDING", "SUCCEEDED", "FAILED"]), providerRefundId: z.string().nullable(), responseCode: z.string().nullable(), reason: z.string(), createdBy: z.string(), createdAt: z.string().datetime(), updatedAt: z.string().datetime() });
export const paymentDetailSchema = z.object({ payment: paymentSummarySchema, committedRefundAmount: z.number().int().nonnegative(), refundableAmount: z.number().int().nonnegative(), refunds: z.array(refundDetailSchema) });
export const paymentPageSchema = z.object({ content: z.array(paymentSummarySchema), page: z.number().int().nonnegative(), size: z.number().int().positive(), totalElements: z.number().int().nonnegative(), totalPages: z.number().int().nonnegative() });
export const braintreeCheckoutDetailsSchema = z.object({
  clientToken: z.string().min(1),
  amount: z.number().int().positive(),
  currency: z.string().length(3),
  providerTransactionReference: z.string().min(1),
});
export const braintreeCheckoutResultSchema = z.object({
  status: z.string().min(1),
  providerPaymentId: z.string().min(1),
});
export type PaymentSummary = z.infer<typeof paymentSummarySchema>;

export type RefundRequest = z.infer<typeof refundRequestSchema>;
