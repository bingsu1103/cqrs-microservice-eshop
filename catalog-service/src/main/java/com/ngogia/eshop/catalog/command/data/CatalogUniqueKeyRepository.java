package com.ngogia.eshop.catalog.command.data;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CatalogUniqueKeyRepository extends JpaRepository<CatalogUniqueKey, String> {

    List<CatalogUniqueKey> findAllByProductIdAndKeyType(UUID productId, String keyType);
}
