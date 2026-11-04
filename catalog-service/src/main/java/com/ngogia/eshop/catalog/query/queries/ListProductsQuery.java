package com.ngogia.eshop.catalog.query.queries;

import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import com.ngogia.eshop.catalog.query.model.ProductSort;

import java.util.UUID;

public record ListProductsQuery(
        ProductStatus status,
        UUID brandId,
        UUID categoryId,
        Long minPrice,
        Long maxPrice,
        String keyword,
        int page,
        int size,
        ProductSort sort
) {
    public ListProductsQuery {
        if (minPrice != null && minPrice < 0 || maxPrice != null && maxPrice < 0) {
            throw new IllegalArgumentException("Price filters must not be negative");
        }
        if (minPrice != null && maxPrice != null && minPrice > maxPrice) {
            throw new IllegalArgumentException("Minimum price must not exceed maximum price");
        }
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("Invalid catalog page request");
        }
        if (keyword != null && keyword.length() > 100) {
            throw new IllegalArgumentException("Search keyword is too long");
        }
        if (sort == null) {
            sort = ProductSort.UPDATED_DESC;
        }
    }
}
