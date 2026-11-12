package com.ngogia.eshop.order.command.event;

import java.time.Instant;
import java.util.UUID;

public record PaymentRefundedEvent(UUID orderId, UUID refundId, long amount,
                                   long cumulativeRefundedAmount, boolean fullyRefunded,
                                   String providerRefundId, Instant occurredAt) {
}
