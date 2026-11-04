package com.ngogia.eshop.catalog.query.data;

import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Document("product_views")
public record ProductView(
        @Id UUID productId,
        String name,
        @Indexed(unique = true) String slug,
        String description,
        UUID brandId,
        UUID categoryId,
        Map<String, String> attributes,
        ProductStatus status,
        List<SkuView> skus,
        long aggregateVersion,
        Instant createdAt,
        Instant updatedAt
) {
    public ProductView {
        attributes = Map.copyOf(attributes);
        skus = List.copyOf(skus);
    }

    public record SkuView(
            UUID skuId,
            String code,
            Map<String, String> optionValues,
            long priceAmount,
            String currency
    ) {
        public SkuView {
            optionValues = Map.copyOf(optionValues);
        }
    }
}
