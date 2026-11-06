package com.ngogia.eshop.cart.client;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public record CatalogProduct(
        UUID productId,
        String name,
        List<CatalogSku> skus,
        List<CatalogMedia> media,
        long version
) {
    public CatalogProduct {
        skus = skus == null ? List.of() : List.copyOf(skus);
        media = media == null ? List.of() : List.copyOf(media);
    }

    public CatalogSku requireSku(UUID skuId) {
        return skus.stream().filter(sku -> sku.skuId().equals(skuId)).findFirst()
                .orElseThrow(() -> new SkuUnavailable(skuId));
    }

    public String primaryImage() {
        return media.stream().min(java.util.Comparator.comparingInt(CatalogMedia::sortOrder))
                .map(CatalogMedia::objectKey).orElse(null);
    }

    public record CatalogSku(UUID skuId, String code, Map<String, String> optionValues,
                             long priceAmount, String currency) {
        public CatalogSku {
            optionValues = optionValues == null ? Map.of() : Map.copyOf(optionValues);
        }
    }

    public record CatalogMedia(String objectKey, String altText, int sortOrder) {
    }
}
