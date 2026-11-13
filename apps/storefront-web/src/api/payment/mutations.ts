import { apiRequest } from "@/api/core/client";
import { providerQueryResponseSchema, refundResponseSchema, type RefundRequest } from "@/api/payment/schemas";

export const paymentApi = {
  queryProvider: (paymentId: string) => apiRequest({ path: `/api/v1/admin/payments/${encodeURIComponent(paymentId)}/provider-query`, method: "POST", schema: providerQueryResponseSchema }),
  refund: (paymentId: string, request: RefundRequest, idempotencyKey: string) => apiRequest({ path: `/api/v1/admin/payments/${encodeURIComponent(paymentId)}/refunds`, method: "POST", body: request, idempotencyKey, schema: refundResponseSchema, timeoutMs: 30_000 }),
};
