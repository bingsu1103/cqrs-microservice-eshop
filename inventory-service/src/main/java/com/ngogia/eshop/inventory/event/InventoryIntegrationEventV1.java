package com.ngogia.eshop.inventory.event;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record InventoryIntegrationEventV1(
        UUID eventId,
        String eventType,
        int eventVersion,
        UUID aggregateId,
        UUID correlationId,
        Instant occurredAt,
        Map<String, Object> data
) {
    public InventoryIntegrationEventV1 {
        data = Map.copyOf(data);
    }
}
