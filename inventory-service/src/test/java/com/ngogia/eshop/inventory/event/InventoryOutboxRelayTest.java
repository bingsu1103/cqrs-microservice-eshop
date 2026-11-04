package com.ngogia.eshop.inventory.event;

import com.ngogia.eshop.inventory.repository.InventoryOutboxRepository;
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

class InventoryOutboxRelayTest {

    private static final Instant NOW = Instant.parse("2026-11-04T12:00:00Z");

    @Test
    void publishesPendingEvents() {
        InventoryOutboxRepository repository = mock(InventoryOutboxRepository.class);
        @SuppressWarnings("unchecked") KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        InventoryOutboxEvent event = event();
        when(repository.findByStatusAndAvailableAtLessThanEqualOrderByCreatedAtAsc(
                eq(OutboxStatus.PENDING), eq(NOW), any(Pageable.class))).thenReturn(List.of(event));
        when(kafka.send("inventory.events", event.getAggregateId().toString(), "{}"))
                .thenReturn(CompletableFuture.completedFuture(null));

        new InventoryOutboxRelay(repository, kafka, Clock.fixed(NOW, ZoneOffset.UTC)).publishPending();
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.PUBLISHED);
    }

    @Test
    void schedulesRetryWhenKafkaFails() {
        InventoryOutboxRepository repository = mock(InventoryOutboxRepository.class);
        @SuppressWarnings("unchecked") KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        InventoryOutboxEvent event = event();
        when(repository.findByStatusAndAvailableAtLessThanEqualOrderByCreatedAtAsc(
                eq(OutboxStatus.PENDING), eq(NOW), any(Pageable.class))).thenReturn(List.of(event));
        var failed = new CompletableFuture<org.springframework.kafka.support.SendResult<String, String>>();
        failed.completeExceptionally(new IllegalStateException("outer", new RuntimeException("broker down")));
        when(kafka.send("inventory.events", event.getAggregateId().toString(), "{}")).thenReturn(failed);

        new InventoryOutboxRelay(repository, kafka, Clock.fixed(NOW, ZoneOffset.UTC)).publishPending();
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(event.getAttempts()).isEqualTo(1);
    }

    private InventoryOutboxEvent event() {
        var integration = new InventoryIntegrationEventV1(UUID.randomUUID(), "StockReserved", 1,
                UUID.randomUUID(), UUID.randomUUID(), NOW, Map.of("quantity", 1));
        return new InventoryOutboxEvent(integration, "inventory.events", "{}");
    }
}
