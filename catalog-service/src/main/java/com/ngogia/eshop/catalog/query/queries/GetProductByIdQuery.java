package com.ngogia.eshop.catalog.query.queries;

import com.ngogia.eshop.catalog.shared.model.ProductStatus;

import java.util.UUID;

public record GetProductByIdQuery(UUID productId, ProductStatus requiredStatus) {
}
