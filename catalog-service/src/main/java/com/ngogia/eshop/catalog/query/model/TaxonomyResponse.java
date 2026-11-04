package com.ngogia.eshop.catalog.query.model;

import com.ngogia.eshop.catalog.query.data.TaxonomyView;
import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import com.ngogia.eshop.catalog.shared.model.TaxonomyType;

import java.time.Instant;
import java.util.UUID;

public record TaxonomyResponse(
        UUID id,
        TaxonomyType type,
        String name,
        String slug,
        ProductStatus status,
        Instant updatedAt
) {
    public static TaxonomyResponse from(TaxonomyView view) {
        return new TaxonomyResponse(
                view.taxonomyId(), view.type(), view.name(), view.slug(), view.status(), view.updatedAt()
        );
    }
}
