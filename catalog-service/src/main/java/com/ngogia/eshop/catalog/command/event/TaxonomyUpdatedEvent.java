package com.ngogia.eshop.catalog.command.event;

import com.ngogia.eshop.catalog.shared.model.TaxonomyType;

import java.time.Instant;
import java.util.UUID;

public record TaxonomyUpdatedEvent(
        UUID taxonomyId,
        TaxonomyType type,
        String name,
        Instant occurredAt
) {
}
