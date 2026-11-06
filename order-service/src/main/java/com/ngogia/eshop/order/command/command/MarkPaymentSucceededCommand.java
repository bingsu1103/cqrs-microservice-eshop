package com.ngogia.eshop.order.command.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.time.Instant;
import java.util.UUID;

public record MarkPaymentSucceededCommand(
        @TargetAggregateIdentifier UUID orderId, String paymentReference, Instant occurredAt) {}
