package com.ngogia.eshop.catalog.command.event;

import com.ngogia.eshop.catalog.command.model.ProductSku;
import com.ngogia.eshop.catalog.shared.model.ProductStatus;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record ProductCreatedEvent(
        UUID productId,
        String name,
        String slug,
        String description,
        UUID brandId,
        UUID categoryId,
        Map<String, String> attributes,
        ProductStatus status,
        List<ProductSku> skus,
        Instant occurredAt
) {
    public ProductCreatedEvent {
        attributes = Map.copyOf(attributes);
        skus = List.copyOf(skus);
    }
}
