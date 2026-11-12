package com.ngogia.eshop.payment.event;

import com.ngogia.eshop.payment.repository.PaymentOutboxRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PaymentOutboxRelayTest {
    private static final Instant NOW = Instant.parse("2026-11-10T07:00:00Z");

    @Test
    void publishesPendingEventAndSchedulesRetryOnFailure() {
        PaymentOutboxRepository repository = mock(PaymentOutboxRepository.class);
        @SuppressWarnings("unchecked") KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        PaymentOutboxEvent success = event();
        when(repository.findByStatusAndAvailableAtLessThanEqualOrderByCreatedAtAsc(
                eq(OutboxStatus.PENDING), eq(NOW), any(Pageable.class))).thenReturn(List.of(success));
        when(kafka.send("payment.events", success.getAggregateId().toString(), "{}"))
                .thenReturn(CompletableFuture.completedFuture(null));
        new PaymentOutboxRelay(repository, kafka, Clock.fixed(NOW, ZoneOffset.UTC)).publishPending();
        assertThat(success.getStatus()).isEqualTo(OutboxStatus.PUBLISHED);

        PaymentOutboxEvent failed = event();
        when(repository.findByStatusAndAvailableAtLessThanEqualOrderByCreatedAtAsc(
                eq(OutboxStatus.PENDING), eq(NOW), any(Pageable.class))).thenReturn(List.of(failed));
        var future = new CompletableFuture<org.springframework.kafka.support.SendResult<String, String>>();
        future.completeExceptionally(new IllegalStateException("broker down"));
        when(kafka.send("payment.events", failed.getAggregateId().toString(), "{}"))
                .thenReturn(future);
        new PaymentOutboxRelay(repository, kafka, Clock.fixed(NOW, ZoneOffset.UTC)).publishPending();
        assertThat(failed.getAttempts()).isEqualTo(1);
        assertThat(failed.getStatus()).isEqualTo(OutboxStatus.PENDING);
    }

    private PaymentOutboxEvent event() {
        var event = new PaymentIntegrationEventV1(UUID.randomUUID(), "PaymentPending", 1,
                UUID.randomUUID(), UUID.randomUUID(), NOW, Map.of("orderId", UUID.randomUUID()));
        return new PaymentOutboxEvent(event, "payment.events", "{}");
    }
}
