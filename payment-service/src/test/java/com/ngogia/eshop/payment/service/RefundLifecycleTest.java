package com.ngogia.eshop.payment.service;

import com.ngogia.eshop.payment.domain.Payment;
import com.ngogia.eshop.payment.domain.PaymentStatus;
import com.ngogia.eshop.payment.domain.Refund;
import com.ngogia.eshop.payment.domain.RefundStatus;
import com.ngogia.eshop.payment.gateway.BraintreeRefundResult;
import com.ngogia.eshop.payment.gateway.VnpayTransactionResult;
import com.ngogia.eshop.payment.repository.PaymentRepository;
import com.ngogia.eshop.payment.repository.RefundRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RefundLifecycleTest {
    private static final Instant NOW = Instant.parse("2026-11-10T08:00:00Z");
    private static final UUID PAYMENT_ID = UUID.fromString("10000000-0000-0000-0000-000000000001");
    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final RefundRepository refunds = mock(RefundRepository.class);
    private final com.ngogia.eshop.payment.event.PaymentOutboxService outbox =
            mock(com.ngogia.eshop.payment.event.PaymentOutboxService.class);
    private final RefundLifecycle lifecycle = new RefundLifecycle(payments, refunds,
            Clock.fixed(NOW, ZoneOffset.UTC), outbox);

    @Test
    void preparesFullRefundAndProtectsRemainingAmount() {
        Payment payment = succeededPayment();
        when(payments.findByIdForUpdate(PAYMENT_ID)).thenReturn(Optional.of(payment));
        when(refunds.sumAmountByPaymentIdAndStatuses(org.mockito.ArgumentMatchers.eq(PAYMENT_ID), any()))
                .thenReturn(0L);

        var prepared = lifecycle.prepare(PAYMENT_ID, 50_000, "key-1", "customer request", "admin");

        assertThat(prepared.created()).isTrue();
        assertThat(prepared.refund().getTransactionType()).isEqualTo("02");
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUND_PENDING);
        verify(refunds).save(any(Refund.class));

        Payment another = succeededPayment();
        when(payments.findByIdForUpdate(PAYMENT_ID)).thenReturn(Optional.of(another));
        when(refunds.sumAmountByPaymentIdAndStatuses(org.mockito.ArgumentMatchers.eq(PAYMENT_ID), any()))
                .thenReturn(40_000L);
        assertThatThrownBy(() -> lifecycle.prepare(PAYMENT_ID, 20_000, "key-2", "reason", "admin"))
                .isInstanceOf(RefundConflict.class).hasMessageContaining("remaining");
    }

    @Test
    void replaysSameIdempotencyKeyButRejectsDifferentTerms() {
        Refund existing = refund(10_000, "key");
        when(refunds.findByIdempotencyKey("key")).thenReturn(Optional.of(existing));
        when(payments.findById(PAYMENT_ID)).thenReturn(Optional.of(succeededPayment()));
        assertThat(lifecycle.prepare(PAYMENT_ID, 10_000, "key", "reason", "admin").created()).isFalse();
        assertThatThrownBy(() -> lifecycle.prepare(PAYMENT_ID, 20_000, "key", "reason", "admin"))
                .isInstanceOf(RefundConflict.class).hasMessageContaining("another refund");
    }

    @Test
    void rechecksIdempotencyAfterLockAndRejectsInvalidStateOrAmount() {
        Payment payment = succeededPayment();
        Refund concurrent = refund(10_000, "concurrent");
        when(refunds.findByIdempotencyKey("concurrent"))
                .thenReturn(Optional.empty(), Optional.of(concurrent));
        when(payments.findByIdForUpdate(PAYMENT_ID)).thenReturn(Optional.of(payment));

        assertThat(lifecycle.prepare(PAYMENT_ID, 10_000, "concurrent", "reason", "admin").created())
                .isFalse();

        Payment pending = new Payment(PAYMENT_ID, UUID.randomUUID(), 50_000, "VND", UUID.randomUUID(),
                "txn-pending", "url", NOW);
        when(payments.findByIdForUpdate(PAYMENT_ID)).thenReturn(Optional.of(pending));
        assertThatThrownBy(() -> lifecycle.prepare(PAYMENT_ID, 1, "state", "reason", "admin"))
                .isInstanceOf(RefundConflict.class).hasMessageContaining("succeeded");

        when(payments.findByIdForUpdate(PAYMENT_ID)).thenReturn(Optional.of(succeededPayment()));
        assertThatThrownBy(() -> lifecycle.prepare(PAYMENT_ID, 0, "zero", "reason", "admin"))
                .isInstanceOf(RefundConflict.class).hasMessageContaining("remaining");
    }

    @Test
    void appliesSuccessAndProviderRejection() {
        Refund success = refund(50_000, "success");
        Payment full = succeededPayment();
        full.beginRefund(NOW);
        when(refunds.findByIdForUpdate(success.getId())).thenReturn(Optional.of(success));
        when(payments.findByIdForUpdate(PAYMENT_ID)).thenReturn(Optional.of(full));
        when(refunds.sumAmountByPaymentIdAndStatuses(org.mockito.ArgumentMatchers.eq(PAYMENT_ID), any()))
                .thenReturn(50_000L);
        lifecycle.apply(success.getId(), new VnpayTransactionResult("response-1", "00", "ok", "00", "pay-1", "02"));
        assertThat(success.getStatus()).isEqualTo(RefundStatus.SUCCEEDED);
        assertThat(success.getProviderRefundId()).isEqualTo("pay-1");
        assertThat(full.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        ArgumentCaptor<com.ngogia.eshop.payment.event.PaymentIntegrationEventV1> event =
                ArgumentCaptor.forClass(com.ngogia.eshop.payment.event.PaymentIntegrationEventV1.class);
        verify(outbox).append(event.capture());
        assertThat(event.getValue().eventType()).isEqualTo("PaymentRefunded");

        Refund failed = refund(10_000, "failed");
        Payment restored = succeededPayment();
        restored.beginRefund(NOW);
        when(refunds.findByIdForUpdate(failed.getId())).thenReturn(Optional.of(failed));
        when(payments.findByIdForUpdate(PAYMENT_ID)).thenReturn(Optional.of(restored));
        lifecycle.apply(failed.getId(), new VnpayTransactionResult("response-2", "95", "rejected", "09", "", "03"));
        assertThat(failed.getStatus()).isEqualTo(RefundStatus.FAILED);
        assertThat(restored.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
    }

    @Test
    void keepsUncertainAndAlreadyTerminalRefundsUnchanged() {
        Refund processing = refund(10_000, "processing");
        Payment payment = succeededPayment();
        payment.beginRefund(NOW);
        when(refunds.findByIdForUpdate(processing.getId())).thenReturn(Optional.of(processing));
        when(payments.findByIdForUpdate(PAYMENT_ID)).thenReturn(Optional.of(payment));

        lifecycle.apply(processing.getId(), new VnpayTransactionResult("response-3", "00", "processing", "05", "r1", "03"));
        assertThat(processing.getStatus()).isEqualTo(RefundStatus.PENDING);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUND_PENDING);

        lifecycle.apply(processing.getId(), new VnpayTransactionResult("response-4", "94", "duplicate", "05", "r1", "03"));
        assertThat(processing.getStatus()).isEqualTo(RefundStatus.PENDING);

        processing.succeed("r1", "00", NOW);
        assertThat(lifecycle.apply(processing.getId(),
                new VnpayTransactionResult("response-5", "95", "late", "09", "r1", "03"))).isSameAs(processing);
    }

    @Test
    void appliesBraintreeSuccessAndRejection() {
        Refund success = refund(10_000, "bt-success");
        Payment partiallyRefunded = succeededPayment();
        partiallyRefunded.beginRefund(NOW);
        when(refunds.findByIdForUpdate(success.getId())).thenReturn(Optional.of(success));
        when(payments.findByIdForUpdate(PAYMENT_ID)).thenReturn(Optional.of(partiallyRefunded));
        when(refunds.sumAmountByPaymentIdAndStatuses(org.mockito.ArgumentMatchers.eq(PAYMENT_ID), any()))
                .thenReturn(10_000L);

        lifecycle.apply(success.getId(), new BraintreeRefundResult(true, "bt-refund-1", null));

        assertThat(success.getStatus()).isEqualTo(RefundStatus.SUCCEEDED);
        assertThat(success.getProviderRefundId()).isEqualTo("bt-refund-1");
        assertThat(success.getResponseCode()).isEqualTo("BRAINTREE_OK");
        assertThat(partiallyRefunded.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);

        Refund failed = refund(10_000, "bt-failed");
        Payment restored = succeededPayment();
        restored.beginRefund(NOW);
        when(refunds.findByIdForUpdate(failed.getId())).thenReturn(Optional.of(failed));
        when(payments.findByIdForUpdate(PAYMENT_ID)).thenReturn(Optional.of(restored));

        lifecycle.apply(failed.getId(), new BraintreeRefundResult(false, null, "not settled"));

        assertThat(failed.getStatus()).isEqualTo(RefundStatus.FAILED);
        assertThat(failed.getResponseCode()).isEqualTo("BRAINTREE_REJECTED");
        assertThat(restored.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
    }

    private Payment succeededPayment() {
        Payment payment = new Payment(PAYMENT_ID, UUID.randomUUID(), 50_000, "VND", UUID.randomUUID(),
                "txn", "url", NOW.minusSeconds(60));
        payment.succeed("pay-1", NOW.minusSeconds(30));
        return payment;
    }

    private Refund refund(long amount, String key) {
        return new Refund(UUID.randomUUID(), PAYMENT_ID, amount, key, amount == 50_000 ? "02" : "03",
                "reason", "admin", NOW);
    }
}
