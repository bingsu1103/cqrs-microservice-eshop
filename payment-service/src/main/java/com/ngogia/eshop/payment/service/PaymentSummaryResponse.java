package com.ngogia.eshop.payment.service;

import com.ngogia.eshop.payment.domain.Payment;
import com.ngogia.eshop.payment.domain.PaymentStatus;
import java.time.Instant;
import java.util.UUID;

public record PaymentSummaryResponse(UUID paymentId, UUID orderId, String provider, String providerTxnRef,
                                     String providerPaymentId, long amount, String currency, PaymentStatus status,
                                     String failureCode, Instant createdAt, Instant updatedAt) {
    static PaymentSummaryResponse from(Payment payment) {
        return new PaymentSummaryResponse(payment.getId(), payment.getOrderId(), payment.getProvider(),
                payment.getProviderTxnRef(), payment.getProviderPaymentId(), payment.getAmount(),
                payment.getCurrency(), payment.getStatus(), payment.getFailureCode(), payment.getCreatedAt(),
                payment.getUpdatedAt());
    }
}
