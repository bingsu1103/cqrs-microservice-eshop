package com.ngogia.eshop.catalog.query.data;

import com.ngogia.eshop.catalog.query.model.ProductSort;
import com.ngogia.eshop.catalog.shared.model.ProductStatus;

import java.util.UUID;

public record ProductSearchCriteria(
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
}
