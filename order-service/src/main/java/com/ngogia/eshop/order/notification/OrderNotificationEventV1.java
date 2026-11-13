package com.ngogia.eshop.order.notification;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record OrderNotificationEventV1(UUID eventId, String eventType, int eventVersion,
                                       UUID aggregateId, UUID correlationId, Instant occurredAt,
                                       Map<String, Object> data) {
}
