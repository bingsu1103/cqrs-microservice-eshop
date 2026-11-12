package com.ngogia.eshop.payment.controller;

import com.ngogia.eshop.payment.domain.Refund;
import com.ngogia.eshop.payment.domain.RefundStatus;

import java.util.UUID;

public record RefundResponse(UUID refundId, UUID paymentId, long amount, RefundStatus status,
                             String providerRefundId, String responseCode) {
    static RefundResponse from(Refund refund) {
        return new RefundResponse(refund.getId(), refund.getPaymentId(), refund.getAmount(), refund.getStatus(),
                refund.getProviderRefundId(), refund.getResponseCode());
    }
}
