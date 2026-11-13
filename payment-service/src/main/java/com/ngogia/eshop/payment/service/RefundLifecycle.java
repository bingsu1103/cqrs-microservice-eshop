package com.ngogia.eshop.payment.service;

import com.ngogia.eshop.payment.domain.Payment;
import com.ngogia.eshop.payment.domain.PaymentStatus;
import com.ngogia.eshop.payment.domain.Refund;
import com.ngogia.eshop.payment.domain.RefundStatus;
import com.ngogia.eshop.payment.gateway.BraintreeRefundResult;
import com.ngogia.eshop.payment.gateway.VnpayTransactionResult;
import com.ngogia.eshop.payment.event.PaymentIntegrationEventV1;
import com.ngogia.eshop.payment.event.PaymentOutboxService;
import com.ngogia.eshop.payment.repository.PaymentRepository;
import com.ngogia.eshop.payment.repository.RefundRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.EnumSet;
import java.util.Map;
import java.util.UUID;

@Service
public class RefundLifecycle {
    private final PaymentRepository payments;
    private final RefundRepository refunds;
    private final Clock clock;
    private final PaymentOutboxService outbox;

    public RefundLifecycle(PaymentRepository payments, RefundRepository refunds, Clock clock,
                           PaymentOutboxService outbox) {
        this.payments = payments;
        this.refunds = refunds;
        this.clock = clock;
        this.outbox = outbox;
    }

    @Transactional
    public PreparedRefund prepare(UUID paymentId, long amount, String idempotencyKey,
                                  String reason, String actor) {
        Refund existing = refunds.findByIdempotencyKey(idempotencyKey).orElse(null);
        if (existing != null) {
            if (!existing.getPaymentId().equals(paymentId) || existing.getAmount() != amount) {
                throw new RefundConflict("Idempotency key was already used for another refund request");
            }
            Payment payment = payments.findById(paymentId).orElseThrow(() -> new PaymentNotFound(paymentId));
            requireSupportedProvider(payment);
            return new PreparedRefund(payment, existing, false);
        }

        Payment payment = payments.findByIdForUpdate(paymentId).orElseThrow(() -> new PaymentNotFound(paymentId));
        requireSupportedProvider(payment);
        existing = refunds.findByIdempotencyKey(idempotencyKey).orElse(null);
        if (existing != null) {
            if (!existing.getPaymentId().equals(paymentId) || existing.getAmount() != amount) {
                throw new RefundConflict("Idempotency key was already used for another refund request");
            }
            return new PreparedRefund(payment, existing, false);
        }
        if (payment.getStatus() != PaymentStatus.SUCCEEDED) {
            throw new RefundConflict("Only a succeeded payment can start a new refund");
        }
        long reserved = refunds.sumAmountByPaymentIdAndStatuses(paymentId,
                EnumSet.of(RefundStatus.PENDING, RefundStatus.SUCCEEDED));
        if (amount <= 0 || amount > payment.getAmount() - reserved) {
            throw new RefundConflict("Refund amount exceeds the remaining refundable amount");
        }
        String type = reserved == 0 && amount == payment.getAmount() ? "02" : "03";
        Refund refund = new Refund(UUID.randomUUID(), paymentId, amount, idempotencyKey, type,
                reason, actor, clock.instant());
        payment.beginRefund(clock.instant());
        refunds.save(refund);
        return new PreparedRefund(payment, refund, true);
    }

    @Transactional
    public Refund apply(UUID refundId, VnpayTransactionResult result) {
        Refund refund = refunds.findByIdForUpdate(refundId)
                .orElseThrow(() -> new IllegalStateException("Refund disappeared: " + refundId));
        if (refund.getStatus() != RefundStatus.PENDING) return refund;
        Payment payment = payments.findByIdForUpdate(refund.getPaymentId())
                .orElseThrow(() -> new PaymentNotFound(refund.getPaymentId()));

        if (result.accepted() && "00".equals(result.transactionStatus())) {
            complete(refund, payment, result.transactionNo(), result.responseCode());
        } else if (!result.accepted() && !"94".equals(result.responseCode())) {
            fail(refund, payment, result.responseCode());
        }
        return refund;
    }

    @Transactional
    public Refund apply(UUID refundId, BraintreeRefundResult result) {
        Refund refund = refunds.findByIdForUpdate(refundId)
                .orElseThrow(() -> new IllegalStateException("Refund disappeared: " + refundId));
        if (refund.getStatus() != RefundStatus.PENDING) return refund;
        Payment payment = payments.findByIdForUpdate(refund.getPaymentId())
                .orElseThrow(() -> new PaymentNotFound(refund.getPaymentId()));

        if (result.successful()) {
            complete(refund, payment, result.refundTransactionId(), "BRAINTREE_OK");
        } else {
            fail(refund, payment, "BRAINTREE_REJECTED");
        }
        return refund;
    }

    private void complete(Refund refund, Payment payment, String providerRefundId, String responseCode) {
        refund.succeed(providerRefundId, responseCode, clock.instant());
        long totalRefunded = refunds.sumAmountByPaymentIdAndStatuses(payment.getId(),
                EnumSet.of(RefundStatus.SUCCEEDED));
        boolean fullyRefunded = totalRefunded >= payment.getAmount();
        payment.completeRefund(fullyRefunded, clock.instant());
        outbox.append(new PaymentIntegrationEventV1(UUID.randomUUID(), "PaymentRefunded", 1,
                payment.getId(), refund.getId(), clock.instant(), Map.of(
                "orderId", payment.getOrderId(), "paymentId", payment.getId(),
                "refundId", refund.getId(), "amount", refund.getAmount(),
                "cumulativeRefundedAmount", totalRefunded, "fullyRefunded", fullyRefunded,
                "providerRefundId", providerRefundId)));
    }

    private void fail(Refund refund, Payment payment, String responseCode) {
        refund.fail(responseCode == null ? "UNKNOWN" : responseCode, clock.instant());
        payment.failRefund(clock.instant());
    }

    private static void requireSupportedProvider(Payment payment) {
        if (!"VNPAY".equals(payment.getProvider()) && !"BRAINTREE".equals(payment.getProvider())) {
            throw new RefundConflict("Refunds are not implemented for " + payment.getProvider() + " payments");
        }
    }

    public record PreparedRefund(Payment payment, Refund refund, boolean created) {
    }
}
