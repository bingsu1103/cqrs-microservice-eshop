package com.ngogia.eshop.payment.service;

import com.ngogia.eshop.payment.domain.Refund;
import com.ngogia.eshop.payment.domain.RefundStatus;
import java.time.Instant;
import java.util.UUID;

public record RefundDetailResponse(UUID refundId, long amount, RefundStatus status, String providerRefundId,
                                   String responseCode, String reason, String createdBy,
                                   Instant createdAt, Instant updatedAt) {
    static RefundDetailResponse from(Refund refund) {
        return new RefundDetailResponse(refund.getId(), refund.getAmount(), refund.getStatus(),
                refund.getProviderRefundId(), refund.getResponseCode(), refund.getReason(), refund.getCreatedBy(),
                refund.getCreatedAt(), refund.getUpdatedAt());
    }
}
