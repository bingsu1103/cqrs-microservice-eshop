package com.ngogia.eshop.catalog.command.command;

import com.ngogia.eshop.catalog.command.model.ProductSku;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record UpdateProductCommand(
        @TargetAggregateIdentifier UUID productId,
        String name,
        String description,
        UUID brandId,
        UUID categoryId,
        Map<String, String> attributes,
        List<ProductSku> skus,
        Instant occurredAt
) {
    public UpdateProductCommand {
        attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
        skus = skus == null ? List.of() : List.copyOf(skus);
    }
}
