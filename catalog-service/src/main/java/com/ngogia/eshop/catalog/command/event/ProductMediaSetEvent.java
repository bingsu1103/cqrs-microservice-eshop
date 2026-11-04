package com.ngogia.eshop.catalog.command.event;

import com.ngogia.eshop.catalog.command.model.ProductMedia;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ProductMediaSetEvent(UUID productId, List<ProductMedia> media, Instant occurredAt) {
    public ProductMediaSetEvent {
        media = List.copyOf(media);
    }
}
