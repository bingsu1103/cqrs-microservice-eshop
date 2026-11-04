package com.ngogia.eshop.catalog.command.command;

import com.ngogia.eshop.catalog.command.model.ProductSku;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record CreateProductCommand(
        UUID productId,
        String name,
        String slug,
        String description,
        UUID brandId,
        UUID categoryId,
        Map<String, String> attributes,
        List<ProductSku> skus,
        Instant occurredAt
) {
    public CreateProductCommand {
        attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
        skus = skus == null ? List.of() : List.copyOf(skus);
    }
}
