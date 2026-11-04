package com.ngogia.eshop.catalog.command.data;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "catalog_unique_key", uniqueConstraints =
        @UniqueConstraint(name = "uq_catalog_key_type_value", columnNames = {"key_type", "normalized_value"}))
public class CatalogUniqueKey {

    public static final String SLUG = "SLUG";
    public static final String SKU = "SKU";
    public static final String BRAND_SLUG = "BRAND_SLUG";
    public static final String CATEGORY_SLUG = "CATEGORY_SLUG";

    @Id
    @Column(name = "unique_key", length = 350, nullable = false)
    private String uniqueKey;

    @Column(name = "key_type", length = 20, nullable = false)
    private String keyType;

    @Column(name = "normalized_value", length = 255, nullable = false)
    private String normalizedValue;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    protected CatalogUniqueKey() {
        // Required by JPA.
    }

    private CatalogUniqueKey(String keyType, String value, UUID productId) {
        this.keyType = Objects.requireNonNull(keyType, "Key type is required");
        this.normalizedValue = normalize(keyType, value);
        this.uniqueKey = keyType + ":" + normalizedValue;
        this.productId = Objects.requireNonNull(productId, "Product id is required");
    }

    public static CatalogUniqueKey slug(String value, UUID productId) {
        return new CatalogUniqueKey(SLUG, value, productId);
    }

    public static CatalogUniqueKey sku(String value, UUID productId) {
        return new CatalogUniqueKey(SKU, value, productId);
    }

    public static CatalogUniqueKey taxonomySlug(String value, UUID taxonomyId, boolean brand) {
        return new CatalogUniqueKey(brand ? BRAND_SLUG : CATEGORY_SLUG, value, taxonomyId);
    }

    public String uniqueKey() {
        return uniqueKey;
    }

    public String keyType() {
        return keyType;
    }

    public String normalizedValue() {
        return normalizedValue;
    }

    public UUID productId() {
        return productId;
    }

    private static String normalize(String keyType, String value) {
        Objects.requireNonNull(value, "Unique value is required");
        String normalized = value.trim();
        return SKU.equals(keyType)
                ? normalized.toUpperCase(Locale.ROOT)
                : normalized.toLowerCase(Locale.ROOT);
    }
}
