package com.ngogia.eshop.payment.service;

import com.ngogia.eshop.payment.domain.PaymentStatus;
import com.ngogia.eshop.payment.event.PaymentIntegrationEventV1;
import com.ngogia.eshop.payment.event.PaymentOutboxService;
import com.ngogia.eshop.payment.gateway.BraintreeTransactionResult;
import com.ngogia.eshop.payment.gateway.VnpayTransactionResult;
import com.ngogia.eshop.payment.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class PaymentReconciliationLifecycle {
    private static final Set<String> TERMINAL_FAILURES = Set.of("02", "04", "07", "09");
    private final PaymentRepository payments;
    private final PaymentOutboxService outbox;
    private final Clock clock;

    public PaymentReconciliationLifecycle(PaymentRepository payments, PaymentOutboxService outbox, Clock clock) {
        this.payments = payments;
        this.outbox = outbox;
        this.clock = clock;
    }

    @Transactional
    public void apply(UUID paymentId, VnpayTransactionResult result) {
        var payment = payments.findByIdForUpdate(paymentId).orElseThrow(() -> new PaymentNotFound(paymentId));
        if (payment.getStatus() != PaymentStatus.PENDING || !result.accepted()
                || !"01".equals(result.transactionType())) return;
        var now = clock.instant();
        if ("00".equals(result.transactionStatus())
                && result.transactionNo() != null && !result.transactionNo().isBlank()) {
            payment.succeed(result.transactionNo(), now);
            outbox.append(event("PaymentSucceeded", paymentId, payment.getIdempotencyKey(), now,
                    Map.of("orderId", payment.getOrderId(), "paymentReference", result.transactionNo())));
        } else if (TERMINAL_FAILURES.contains(result.transactionStatus())) {
            payment.fail("STATUS_" + result.transactionStatus(), now);
            outbox.append(event("PaymentFailed", paymentId, payment.getIdempotencyKey(), now,
                    Map.of("orderId", payment.getOrderId(),
                            "reason", "VNPAY transaction status " + result.transactionStatus())));
        }
    }

    @Transactional
    public void apply(UUID paymentId, BraintreeTransactionResult result) {
        var payment = payments.findByIdForUpdate(paymentId).orElseThrow(() -> new PaymentNotFound(paymentId));
        if (payment.getStatus() != PaymentStatus.PENDING) return;
        var now = clock.instant();
        if (result.state() == BraintreeTransactionResult.State.SUCCEEDED
                && result.transactionId() != null && !result.transactionId().isBlank()) {
            payment.succeed(result.transactionId(), now);
            outbox.append(event("PaymentSucceeded", paymentId, payment.getIdempotencyKey(), now,
                    Map.of("orderId", payment.getOrderId(), "paymentReference", result.transactionId())));
        } else if (result.state() == BraintreeTransactionResult.State.FAILED) {
            payment.fail("BRAINTREE_" + result.detail(), now);
            outbox.append(event("PaymentFailed", paymentId, payment.getIdempotencyKey(), now,
                    Map.of("orderId", payment.getOrderId(),
                            "reason", "Braintree transaction status " + result.detail())));
        }
    }

    private static PaymentIntegrationEventV1 event(String type, UUID paymentId, UUID correlationId,
                                                    java.time.Instant now, Map<String, Object> data) {
        return new PaymentIntegrationEventV1(UUID.randomUUID(), type, 1, paymentId, correlationId, now, data);
    }
}
