package com.ngogia.eshop.catalog.command.event;

import com.ngogia.eshop.catalog.command.model.ProductSku;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record ProductUpdatedEvent(
        UUID productId,
        String name,
        String description,
        UUID brandId,
        UUID categoryId,
        Map<String, String> attributes,
        List<ProductSku> skus,
        Instant occurredAt
) {
    public ProductUpdatedEvent {
        attributes = Map.copyOf(attributes);
        skus = List.copyOf(skus);
    }
}
