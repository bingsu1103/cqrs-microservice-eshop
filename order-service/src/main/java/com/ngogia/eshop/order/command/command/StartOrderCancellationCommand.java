package com.ngogia.eshop.order.command.command;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.time.Instant;
import java.util.UUID;

public record StartOrderCancellationCommand(
        @TargetAggregateIdentifier UUID orderId, String reason, Instant occurredAt) {}
