package com.ngogia.eshop.catalog.query.data;

import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;
import java.util.UUID;

public interface ProductViewRepository extends MongoRepository<ProductView, UUID>, ProductViewSearchRepository {

    Optional<ProductView> findBySlug(String slug);

    Optional<ProductView> findByProductIdAndStatus(UUID productId, ProductStatus status);

    Optional<ProductView> findBySlugAndStatus(String slug, ProductStatus status);
}
