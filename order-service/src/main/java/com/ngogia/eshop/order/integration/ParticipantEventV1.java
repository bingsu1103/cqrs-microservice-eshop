package com.ngogia.eshop.order.integration;

import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.UUID;

public record ParticipantEventV1(
        UUID eventId,
        String eventType,
        int eventVersion,
        UUID aggregateId,
        UUID correlationId,
        Instant occurredAt,
        JsonNode data
) {
}
