package com.ngogia.eshop.catalog.command.event;

import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import com.ngogia.eshop.catalog.shared.model.TaxonomyType;

import java.time.Instant;
import java.util.UUID;

public record TaxonomyStatusChangedEvent(
        UUID taxonomyId,
        TaxonomyType type,
        ProductStatus status,
        Instant occurredAt
) {
}
