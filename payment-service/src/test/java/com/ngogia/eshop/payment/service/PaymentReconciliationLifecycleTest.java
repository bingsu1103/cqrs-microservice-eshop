package com.ngogia.eshop.payment.service;

import com.ngogia.eshop.payment.domain.Payment;
import com.ngogia.eshop.payment.domain.PaymentStatus;
import com.ngogia.eshop.payment.event.PaymentIntegrationEventV1;
import com.ngogia.eshop.payment.event.PaymentOutboxService;
import com.ngogia.eshop.payment.gateway.BraintreeTransactionResult;
import com.ngogia.eshop.payment.gateway.VnpayTransactionResult;
import com.ngogia.eshop.payment.repository.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PaymentReconciliationLifecycleTest {
    private static final Instant NOW = Instant.parse("2026-11-11T06:00:00Z");
    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final PaymentOutboxService outbox = mock(PaymentOutboxService.class);
    private final PaymentReconciliationLifecycle lifecycle = new PaymentReconciliationLifecycle(
            payments, outbox, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void appliesSuccessfulQueryAndEmitsEvent() {
        Payment payment = pending();
        when(payments.findByIdForUpdate(payment.getId())).thenReturn(Optional.of(payment));

        lifecycle.apply(payment.getId(), result("00", "00", "01", "vnp-1"));

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        ArgumentCaptor<PaymentIntegrationEventV1> event = ArgumentCaptor.forClass(PaymentIntegrationEventV1.class);
        verify(outbox).append(event.capture());
        assertThat(event.getValue().eventType()).isEqualTo("PaymentSucceeded");
    }

    @Test
    void appliesTerminalFailureButLeavesPendingOrUnrelatedResultsUntouched() {
        Payment failed = pending();
        when(payments.findByIdForUpdate(failed.getId())).thenReturn(Optional.of(failed));
        lifecycle.apply(failed.getId(), result("00", "09", "01", "vnp-1"));
        assertThat(failed.getStatus()).isEqualTo(PaymentStatus.FAILED);

        Payment pending = pending();
        when(payments.findByIdForUpdate(pending.getId())).thenReturn(Optional.of(pending));
        lifecycle.apply(pending.getId(), result("00", "01", "01", "vnp-2"));
        assertThat(pending.getStatus()).isEqualTo(PaymentStatus.PENDING);

        Payment unrelated = pending();
        when(payments.findByIdForUpdate(unrelated.getId())).thenReturn(Optional.of(unrelated));
        lifecycle.apply(unrelated.getId(), result("00", "00", "03", "refund-1"));
        assertThat(unrelated.getStatus()).isEqualTo(PaymentStatus.PENDING);
    }

    @Test
    void ignoresAlreadyTerminalPayment() {
        Payment payment = pending();
        payment.succeed("vnp-1", NOW.minusSeconds(1));
        when(payments.findByIdForUpdate(payment.getId())).thenReturn(Optional.of(payment));
        lifecycle.apply(payment.getId(), result("00", "00", "01", "vnp-1"));
        verifyNoInteractions(outbox);
    }

    @Test
    void appliesBraintreeSuccessFailureAndKeepsUncertainStatePending() {
        Payment success = pending();
        when(payments.findByIdForUpdate(success.getId())).thenReturn(Optional.of(success));
        lifecycle.apply(success.getId(), new BraintreeTransactionResult(
                BraintreeTransactionResult.State.SUCCEEDED, "bt-sale-1", "SETTLING"));
        assertThat(success.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);

        Payment failed = pending();
        when(payments.findByIdForUpdate(failed.getId())).thenReturn(Optional.of(failed));
        lifecycle.apply(failed.getId(), new BraintreeTransactionResult(
                BraintreeTransactionResult.State.FAILED, "bt-sale-2", "PROCESSOR_DECLINED"));
        assertThat(failed.getStatus()).isEqualTo(PaymentStatus.FAILED);

        Payment uncertain = pending();
        when(payments.findByIdForUpdate(uncertain.getId())).thenReturn(Optional.of(uncertain));
        lifecycle.apply(uncertain.getId(), new BraintreeTransactionResult(
                BraintreeTransactionResult.State.NOT_FOUND, null, "not found"));
        assertThat(uncertain.getStatus()).isEqualTo(PaymentStatus.PENDING);
    }

    private Payment pending() {
        return new Payment(UUID.randomUUID(), UUID.randomUUID(), 50_000, "VND", UUID.randomUUID(),
                "txn-" + UUID.randomUUID(), "url", NOW.minusSeconds(600));
    }

    private VnpayTransactionResult result(String code, String status, String type, String transactionNo) {
        return new VnpayTransactionResult("response", code, "message", status, transactionNo, type);
    }
}
