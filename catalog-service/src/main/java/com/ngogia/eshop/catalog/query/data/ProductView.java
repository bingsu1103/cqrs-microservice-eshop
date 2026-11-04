package com.ngogia.eshop.catalog.query.data;

import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Document("product_views")
@CompoundIndexes({
        @CompoundIndex(name = "idx_product_status_updated", def = "{'status': 1, 'updatedAt': -1}"),
        @CompoundIndex(name = "idx_product_brand_status", def = "{'brandId': 1, 'status': 1}"),
        @CompoundIndex(name = "idx_product_category_status", def = "{'categoryId': 1, 'status': 1}"),
        @CompoundIndex(name = "idx_product_status_min_price", def = "{'status': 1, 'minPrice': 1}")
})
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
        List<MediaView> media,
        long minPrice,
        long maxPrice,
        long aggregateVersion,
        Instant createdAt,
        Instant updatedAt
) {
    public ProductView {
        attributes = Map.copyOf(attributes);
        skus = List.copyOf(skus);
        media = List.copyOf(media);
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

    public record MediaView(String objectKey, String altText, int sortOrder) {
    }
}
