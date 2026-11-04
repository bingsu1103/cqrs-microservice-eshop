package com.ngogia.eshop.catalog.command.command;

import com.ngogia.eshop.catalog.command.model.ProductMedia;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SetProductMediaCommand(
        @TargetAggregateIdentifier UUID productId,
        List<ProductMedia> media,
        Instant occurredAt
) {
    public SetProductMediaCommand {
        media = media == null ? List.of() : List.copyOf(media);
    }
}
