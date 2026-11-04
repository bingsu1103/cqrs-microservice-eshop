package com.ngogia.eshop.catalog.query.queries;

import com.ngogia.eshop.catalog.shared.model.ProductStatus;

public record GetProductBySlugQuery(String slug, ProductStatus requiredStatus) {
}
