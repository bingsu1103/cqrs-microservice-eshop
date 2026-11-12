package com.ngogia.eshop.payment.service;

import com.ngogia.eshop.payment.domain.Payment;
import com.ngogia.eshop.payment.domain.Refund;
import com.ngogia.eshop.payment.domain.RefundStatus;
import com.ngogia.eshop.payment.gateway.VnpayTransactionClient;
import com.ngogia.eshop.payment.gateway.VnpayTransactionResult;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class RefundServiceTest {
    @Test
    void callsProviderThenAppliesResult() {
        Instant now = Instant.parse("2026-11-10T08:00:00Z");
        RefundLifecycle lifecycle = mock(RefundLifecycle.class);
        VnpayTransactionClient client = mock(VnpayTransactionClient.class);
        Payment payment = new Payment(UUID.randomUUID(), UUID.randomUUID(), 50_000, "VND", UUID.randomUUID(),
                "txn", "url", now);
        payment.succeed("pay-1", now);
        Refund refund = new Refund(UUID.randomUUID(), payment.getId(), 50_000, "key", "02",
                "reason", "admin", now);
        when(lifecycle.prepare(payment.getId(), 50_000, "key", "reason", "admin"))
                .thenReturn(new RefundLifecycle.PreparedRefund(payment, refund, true));
        var provider = new VnpayTransactionResult("response-1", "00", "ok", "00", "pay-1", "02");
        when(client.refund(payment, refund, now)).thenReturn(provider);
        when(lifecycle.apply(refund.getId(), provider)).thenReturn(refund);

        Refund result = new RefundService(lifecycle, client, Clock.fixed(now, ZoneOffset.UTC))
                .refund(payment.getId(), 50_000, "key", "reason", "admin");

        assertThat(result).isSameAs(refund);
        verify(lifecycle).apply(refund.getId(), provider);
    }

    @Test
    void returnsTerminalIdempotentReplayWithoutCallingProvider() {
        Instant now = Instant.parse("2026-11-10T08:00:00Z");
        RefundLifecycle lifecycle = mock(RefundLifecycle.class);
        VnpayTransactionClient client = mock(VnpayTransactionClient.class);
        Payment payment = new Payment(UUID.randomUUID(), UUID.randomUUID(), 50_000, "VND", UUID.randomUUID(),
                "txn", "url", now);
        payment.succeed("pay-1", now);
        Refund refund = new Refund(UUID.randomUUID(), payment.getId(), 50_000, "key", "02",
                "reason", "admin", now);
        refund.succeed("refund-1", "00", now);
        assertThat(refund.getStatus()).isEqualTo(RefundStatus.SUCCEEDED);
        when(lifecycle.prepare(payment.getId(), 50_000, "key", "reason", "admin"))
                .thenReturn(new RefundLifecycle.PreparedRefund(payment, refund, false));

        Refund result = new RefundService(lifecycle, client, Clock.fixed(now, ZoneOffset.UTC))
                .refund(payment.getId(), 50_000, "key", "reason", "admin");

        assertThat(result).isSameAs(refund);
        verifyNoInteractions(client);
    }
}
