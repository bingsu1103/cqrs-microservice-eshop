package com.ngogia.eshop.catalog.query.data;

import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductViewRepository extends MongoRepository<ProductView, UUID> {

    Optional<ProductView> findBySlug(String slug);

    List<ProductView> findAllByStatusOrderByUpdatedAtDesc(ProductStatus status);
}
