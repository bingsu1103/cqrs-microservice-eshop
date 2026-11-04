package com.ngogia.eshop.catalog.command.event;

import com.ngogia.eshop.catalog.shared.model.ProductStatus;

import java.time.Instant;
import java.util.UUID;

public record ProductStatusChangedEvent(
        UUID productId,
        ProductStatus status,
        Instant occurredAt
) {
}
