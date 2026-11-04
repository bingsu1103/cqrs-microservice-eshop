package com.ngogia.eshop.catalog.query.model;

import com.ngogia.eshop.catalog.query.data.ProductView;
import com.ngogia.eshop.catalog.shared.model.ProductStatus;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record ProductResponse(
        UUID productId,
        String name,
        String slug,
        String description,
        UUID brandId,
        UUID categoryId,
        Map<String, String> attributes,
        ProductStatus status,
        List<SkuResponse> skus,
        long version,
        Instant updatedAt
) {
    public static ProductResponse from(ProductView view) {
        return new ProductResponse(
                view.productId(),
                view.name(),
                view.slug(),
                view.description(),
                view.brandId(),
                view.categoryId(),
                view.attributes(),
                view.status(),
                view.skus().stream().map(SkuResponse::from).toList(),
                view.aggregateVersion(),
                view.updatedAt()
        );
    }

    public record SkuResponse(
            UUID skuId,
            String code,
            Map<String, String> optionValues,
            long priceAmount,
            String currency
    ) {
        static SkuResponse from(ProductView.SkuView sku) {
            return new SkuResponse(
                    sku.skuId(), sku.code(), sku.optionValues(), sku.priceAmount(), sku.currency()
            );
        }
    }
}
