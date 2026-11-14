import { apiRequest } from "@/api/core/client";
import { braintreeCheckoutDetailsSchema, braintreeCheckoutResultSchema, paymentDetailSchema, paymentPageSchema, providerQueryResponseSchema, refundResponseSchema, type RefundRequest } from "@/api/payment/schemas";

export const paymentKeys = {
  all: ["payments"] as const,
  list: (params: Record<string, string | number | undefined>) => [...paymentKeys.all, "list", params] as const,
  detail: (paymentId: string) => [...paymentKeys.all, "detail", paymentId] as const,
  reconciliation: (page: number) => [...paymentKeys.all, "reconciliation", page] as const,
  braintree: (reference: string) => [...paymentKeys.all, "braintree", reference] as const,
};

export const paymentApi = {
  list: (params: { status?: string; provider?: string; q?: string; page?: number; size?: number }) => apiRequest({ path: "/api/v1/admin/payments", search: params, schema: paymentPageSchema }),
  detail: (paymentId: string) => apiRequest({ path: `/api/v1/admin/payments/${encodeURIComponent(paymentId)}`, schema: paymentDetailSchema }),
  reconciliation: (page = 0) => apiRequest({ path: "/api/v1/admin/payments/reconciliation", search: { olderThanMinutes: 5, page, size: 20 }, schema: paymentPageSchema }),
  queryProvider: (paymentId: string) => apiRequest({ path: `/api/v1/admin/payments/${encodeURIComponent(paymentId)}/provider-query`, method: "POST", schema: providerQueryResponseSchema }),
  refund: (paymentId: string, request: RefundRequest, idempotencyKey: string) => apiRequest({ path: `/api/v1/admin/payments/${encodeURIComponent(paymentId)}/refunds`, method: "POST", body: request, idempotencyKey, schema: refundResponseSchema, timeoutMs: 30_000 }),
  braintreeDetails: (reference: string) => apiRequest({ path: `/api/v1/payments/braintree/${encodeURIComponent(reference)}/client-token`, schema: braintreeCheckoutDetailsSchema }),
  braintreeCheckout: (reference: string, paymentMethodNonce: string, idempotencyKey: string) => apiRequest({ path: `/api/v1/payments/braintree/${encodeURIComponent(reference)}/checkout`, method: "POST", body: { paymentMethodNonce }, idempotencyKey, schema: braintreeCheckoutResultSchema, timeoutMs: 30_000 }),
};
