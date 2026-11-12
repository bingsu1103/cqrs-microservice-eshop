package com.ngogia.eshop.payment.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentTest {
    private static final Instant NOW = Instant.parse("2026-11-10T07:00:00Z");

    @Test
    void followsPendingToSucceededStateMachineIdempotently() {
        Payment payment = payment();
        payment.succeed("vnp-1", NOW.plusSeconds(1));
        payment.succeed("vnp-1", NOW.plusSeconds(2));
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(payment.getProviderPaymentId()).isEqualTo("vnp-1");
        assertThatThrownBy(() -> payment.fail("24", NOW)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void supportsFailureAndCancellationButRejectsInvalidTerms() {
        Payment failed = payment();
        failed.fail("24", NOW);
        failed.fail("24", NOW.plusSeconds(1));
        assertThat(failed.getStatus()).isEqualTo(PaymentStatus.FAILED);

        Payment cancelled = payment();
        cancelled.cancel(NOW);
        cancelled.cancel(NOW);
        assertThat(cancelled.getStatus()).isEqualTo(PaymentStatus.CANCELLED);
        cancelled.succeedAfterCancellation("late-vnp", NOW.plusSeconds(2));
        assertThat(cancelled.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(cancelled.getProviderPaymentId()).isEqualTo("late-vnp");

        assertThatThrownBy(() -> payment().succeedAfterCancellation("invalid", NOW))
                .isInstanceOf(IllegalStateException.class);

        assertThatThrownBy(() -> new Payment(UUID.randomUUID(), UUID.randomUUID(), 0, "VND",
                UUID.randomUUID(), "ref", "url", NOW)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Payment(UUID.randomUUID(), UUID.randomUUID(), 1, "USD",
                UUID.randomUUID(), "ref", "url", NOW)).hasMessageContaining("VND");
    }

    @Test
    void tracksRefundLifecycleForPartialFullAndFailure() {
        Payment partial = payment();
        partial.succeed("vnp-1", NOW);
        partial.beginRefund(NOW);
        partial.completeRefund(false, NOW);
        assertThat(partial.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);

        partial.beginRefund(NOW);
        partial.completeRefund(true, NOW);
        assertThat(partial.getStatus()).isEqualTo(PaymentStatus.REFUNDED);

        Payment failedRefund = payment();
        failedRefund.succeed("vnp-2", NOW);
        failedRefund.beginRefund(NOW);
        failedRefund.failRefund(NOW);
        assertThat(failedRefund.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
    }

    private Payment payment() {
        return new Payment(UUID.randomUUID(), UUID.randomUUID(), 50_000, "vnd", UUID.randomUUID(),
                "ref", "https://pay", NOW);
    }
}
