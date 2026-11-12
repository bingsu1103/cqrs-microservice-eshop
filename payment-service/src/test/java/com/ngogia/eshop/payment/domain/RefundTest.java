package com.ngogia.eshop.payment.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RefundTest {
    private static final Instant NOW = Instant.parse("2026-11-10T08:00:00Z");

    @Test
    void followsSuccessfulAndFailedStateTransitionsIdempotently() {
        Refund succeeded = refund("02");
        succeeded.succeed("vnp-refund-1", "00", NOW.plusSeconds(1));
        succeeded.succeed("vnp-refund-1", "00", NOW.plusSeconds(2));
        assertThat(succeeded.getStatus()).isEqualTo(RefundStatus.SUCCEEDED);
        assertThat(succeeded.getProviderRefundId()).isEqualTo("vnp-refund-1");

        Refund failed = refund("03");
        failed.fail("95", NOW);
        failed.fail("95", NOW.plusSeconds(1));
        assertThat(failed.getStatus()).isEqualTo(RefundStatus.FAILED);
        assertThatThrownBy(() -> failed.succeed("x", "00", NOW)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void validatesAmountAndTransactionType() {
        assertThatThrownBy(() -> new Refund(UUID.randomUUID(), UUID.randomUUID(), 0, "key", "02",
                "reason", "admin", NOW)).hasMessageContaining("positive");
        assertThatThrownBy(() -> new Refund(UUID.randomUUID(), UUID.randomUUID(), 1, "key", "01",
                "reason", "admin", NOW)).hasMessageContaining("Unsupported");
        assertThat(refund("02").getProviderRequestId()).hasSize(32);
    }

    private Refund refund(String type) {
        return new Refund(UUID.randomUUID(), UUID.randomUUID(), 10_000, "key", type,
                "customer request", "admin", NOW);
    }
}
