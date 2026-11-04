package com.ngogia.eshop.catalog.command.data;

import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import com.ngogia.eshop.catalog.shared.model.TaxonomyType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "catalog_taxonomy_state")
public class CatalogTaxonomyState {
    @Id
    @Column(name = "taxonomy_id", nullable = false)
    private UUID taxonomyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "taxonomy_type", length = 20, nullable = false)
    private TaxonomyType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20, nullable = false)
    private ProductStatus status;

    protected CatalogTaxonomyState() {
    }

    public CatalogTaxonomyState(UUID taxonomyId, TaxonomyType type, ProductStatus status) {
        this.taxonomyId = taxonomyId;
        this.type = type;
        this.status = status;
    }

    public void changeStatus(ProductStatus status) {
        this.status = status;
    }

    public TaxonomyType type() { return type; }
    public ProductStatus status() { return status; }
}
