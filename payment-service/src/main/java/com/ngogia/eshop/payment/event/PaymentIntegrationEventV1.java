package com.ngogia.eshop.payment.event;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record PaymentIntegrationEventV1(UUID eventId, String eventType, int eventVersion,
                                        UUID aggregateId, UUID correlationId, Instant occurredAt,
                                        Map<String, Object> data) {
    public PaymentIntegrationEventV1 {
        data = Map.copyOf(data);
    }
}
