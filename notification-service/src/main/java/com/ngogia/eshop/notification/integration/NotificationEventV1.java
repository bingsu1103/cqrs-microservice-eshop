package com.ngogia.eshop.notification.integration;

import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.UUID;

public record NotificationEventV1(UUID eventId, String eventType, int eventVersion,
                                  UUID aggregateId, UUID correlationId, Instant occurredAt, JsonNode data) {
}
