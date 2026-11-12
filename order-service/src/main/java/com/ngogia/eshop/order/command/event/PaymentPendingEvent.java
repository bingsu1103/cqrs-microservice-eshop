package com.ngogia.eshop.order.command.event;

import java.time.Instant;
import java.util.UUID;

public record PaymentPendingEvent(UUID orderId, String paymentUrl, Instant occurredAt) {}
