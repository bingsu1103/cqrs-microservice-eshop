package com.ngogia.eshop.catalog.command.data;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CatalogTaxonomyStateRepository extends JpaRepository<CatalogTaxonomyState, UUID> {
}
