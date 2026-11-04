package com.ngogia.eshop.catalog.query.data;

import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import com.ngogia.eshop.catalog.shared.model.TaxonomyType;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.UUID;

@Document("taxonomy_views")
@CompoundIndexes({
        @CompoundIndex(name = "uq_taxonomy_type_slug", def = "{'type': 1, 'slug': 1}", unique = true),
        @CompoundIndex(name = "idx_taxonomy_type_status_name", def = "{'type': 1, 'status': 1, 'name': 1}")
})
public record TaxonomyView(
        @Id UUID taxonomyId,
        TaxonomyType type,
        String name,
        String slug,
        ProductStatus status,
        long aggregateVersion,
        Instant createdAt,
        Instant updatedAt
) {
}
