package com.ngogia.eshop.catalog.command.command;

import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.time.Instant;
import java.util.UUID;

public record ChangeProductStatusCommand(
        @TargetAggregateIdentifier UUID productId,
        ProductStatus status,
        Instant occurredAt
) {
}
