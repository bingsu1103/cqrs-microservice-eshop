package com.ngogia.eshop.inventory.event;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class InventoryOutboxEventTest {

    @Test
    void transitionsFromPendingToPublished() {
        Instant now = Instant.parse("2026-11-04T12:00:00Z");
        InventoryOutboxEvent event = event(now);
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.PENDING);
        event.markPublished(now.plusSeconds(1));
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.PUBLISHED);
    }

    @Test
    void retriesWithBackoffAndEventuallyMovesToDead() {
        Instant now = Instant.parse("2026-11-04T12:00:00Z");
        InventoryOutboxEvent event = event(now);
        event.markFailed(now, null);
        assertThat(event.getAttempts()).isEqualTo(1);
        assertThat(event.getAvailableAt()).isAfter(now);
        for (int index = 1; index < 10; index++) event.markFailed(now, "x".repeat(1200));
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.DEAD);
        assertThat(event.getAttempts()).isEqualTo(10);
    }

    private InventoryOutboxEvent event(Instant now) {
        UUID id = UUID.randomUUID();
        var integration = new InventoryIntegrationEventV1(
                id, "StockReserved", 1, UUID.randomUUID(), UUID.randomUUID(), now, Map.of("quantity", 1));
        return new InventoryOutboxEvent(integration, "inventory.events", "{}");
    }
}
