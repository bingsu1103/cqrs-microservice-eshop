package com.ngogia.eshop.catalog.query.data;

import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import com.ngogia.eshop.catalog.shared.model.TaxonomyType;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TaxonomyViewRepository extends MongoRepository<TaxonomyView, UUID> {
    List<TaxonomyView> findAllByTypeAndStatusOrderByName(TaxonomyType type, ProductStatus status);
    List<TaxonomyView> findAllByTypeOrderByName(TaxonomyType type);
    Optional<TaxonomyView> findByTypeAndSlugAndStatus(TaxonomyType type, String slug, ProductStatus status);
}
