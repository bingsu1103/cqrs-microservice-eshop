package com.ngogia.eshop.catalog.command.model;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record CatalogIntegrationEventV1(
        UUID eventId,
        String eventType,
        UUID aggregateId,
        Instant occurredAt,
        Map<String, Object> data
) {
    public CatalogIntegrationEventV1 {
        data = Map.copyOf(data);
    }
}
