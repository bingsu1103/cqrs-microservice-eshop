package com.ngogia.eshop.catalog.command.command;

import com.ngogia.eshop.catalog.shared.model.TaxonomyType;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.time.Instant;
import java.util.UUID;

public record UpdateTaxonomyCommand(
        @TargetAggregateIdentifier UUID taxonomyId,
        TaxonomyType type,
        String name,
        Instant occurredAt
) {
}
