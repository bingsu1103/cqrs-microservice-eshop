package com.ngogia.eshop.order.command.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.time.Instant;
import java.util.UUID;

public record MarkPaymentRecoveryRequiredCommand(@TargetAggregateIdentifier UUID orderId,
                                                  String paymentReference, String reason,
                                                  Instant occurredAt) {
}
