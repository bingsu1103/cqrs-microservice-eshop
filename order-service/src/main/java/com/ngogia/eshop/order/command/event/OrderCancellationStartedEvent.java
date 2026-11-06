package com.ngogia.eshop.order.command.event;

import java.time.Instant;
import java.util.UUID;

public record OrderCancellationStartedEvent(UUID orderId, String reason, Instant occurredAt) {}
