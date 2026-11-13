package com.ngogia.eshop.order.notification;

import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderNotificationOutboxRelayTest {
    private static final Instant NOW = Instant.parse("2026-11-13T09:00:00Z");
    private final OrderNotificationOutboxRepository repository = mock(OrderNotificationOutboxRepository.class);
    private final KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void publishesVersionedEnvelopeAndMarksEventPublished() {
        OrderNotificationOutbox event = event("{\"recipientEmail\":\"buyer@example.com\"}");
        when(repository.findByStatusAndAvailableAtLessThanEqualOrderByCreatedAtAsc(
                eq(NotificationOutboxStatus.PENDING), eq(NOW), any())).thenReturn(List.of(event));
        when(kafka.send(eq("order.events"), eq(event.getOrderId().toString()), any()))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));

        relay().publishPending();

        var payload = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(kafka).send(eq("order.events"), eq(event.getOrderId().toString()), payload.capture());
        assertThat(payload.getValue()).contains("\"eventType\":\"OrderConfirmed\"")
                .contains("\"eventVersion\":1").contains("buyer@example.com");
        assertThat(event.getStatus()).isEqualTo(NotificationOutboxStatus.PUBLISHED);
        assertThat(event.getPublishedAt()).isEqualTo(NOW);
    }

    @Test
    void retriesKafkaFailureAndEventuallyMarksDead() {
        OrderNotificationOutbox event = event("{}");
        when(repository.findByStatusAndAvailableAtLessThanEqualOrderByCreatedAtAsc(
                eq(NotificationOutboxStatus.PENDING), eq(NOW), any())).thenReturn(List.of(event));
        when(kafka.send(any(), any(), any())).thenReturn(CompletableFuture.failedFuture(
                new IllegalStateException("broker down")));

        for (int attempt = 0; attempt < 10; attempt++) relay().publishPending();

        assertThat(event.getStatus()).isEqualTo(NotificationOutboxStatus.DEAD);
        assertThat(event.getAttempts()).isEqualTo(10);
        assertThat(event.getLastError()).isEqualTo("broker down");
    }

    private OrderNotificationOutboxRelay relay() {
        return new OrderNotificationOutboxRelay(repository, kafka, mapper,
                Clock.fixed(NOW, ZoneOffset.UTC), "order.events");
    }

    private OrderNotificationOutbox event(String payload) {
        return new OrderNotificationOutbox(UUID.randomUUID(), "OrderConfirmed", payload, NOW);
    }
}
