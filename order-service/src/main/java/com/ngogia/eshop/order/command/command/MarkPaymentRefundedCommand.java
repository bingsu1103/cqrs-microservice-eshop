package com.ngogia.eshop.order.command.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.time.Instant;
import java.util.UUID;

public record MarkPaymentRefundedCommand(@TargetAggregateIdentifier UUID orderId, UUID refundId,
                                         long amount, long cumulativeRefundedAmount,
                                         boolean fullyRefunded, String providerRefundId,
                                         Instant occurredAt) {
}
