package com.ngogia.eshop.catalog.command.command;

import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import com.ngogia.eshop.catalog.shared.model.TaxonomyType;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.time.Instant;
import java.util.UUID;

public record ChangeTaxonomyStatusCommand(
        @TargetAggregateIdentifier UUID taxonomyId,
        TaxonomyType type,
        ProductStatus status,
        Instant occurredAt
) {
}
