package com.ngogia.eshop.catalog.command.aggregate;

import com.ngogia.eshop.catalog.command.command.ChangeProductStatusCommand;
import com.ngogia.eshop.catalog.command.command.CreateProductCommand;
import com.ngogia.eshop.catalog.command.command.UpdateProductCommand;
import com.ngogia.eshop.catalog.command.command.SetProductMediaCommand;
import com.ngogia.eshop.catalog.command.event.ProductCreatedEvent;
import com.ngogia.eshop.catalog.command.event.ProductStatusChangedEvent;
import com.ngogia.eshop.catalog.command.event.ProductUpdatedEvent;
import com.ngogia.eshop.catalog.command.event.ProductMediaSetEvent;
import com.ngogia.eshop.catalog.command.model.ProductMedia;
import com.ngogia.eshop.catalog.command.model.ProductSku;
import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

@Aggregate
public class ProductAggregate {

    private static final Pattern SLUG_PATTERN = Pattern.compile("^[a-z0-9]+(?:-[a-z0-9]+)*$");

    @AggregateIdentifier
    private UUID productId;
    private String name;
    private String slug;
    private String description;
    private UUID brandId;
    private UUID categoryId;
    private Map<String, String> attributes;
    private ProductStatus status;
    private List<ProductSku> skus;
    private List<ProductMedia> media;

    protected ProductAggregate() {
        // Required by Axon when an aggregate is rehydrated from its events.
    }

    @CommandHandler
    public ProductAggregate(CreateProductCommand command) {
        validateIdentity(command.productId(), command.occurredAt());
        validateProduct(command.name(), command.description(), command.brandId(), command.categoryId(), command.skus());
        String normalizedSlug = requireText(command.slug(), "Product slug").toLowerCase();
        if (!SLUG_PATTERN.matcher(normalizedSlug).matches()) {
            throw new IllegalArgumentException("Product slug must use lowercase letters, numbers and hyphens");
        }

        AggregateLifecycle.apply(new ProductCreatedEvent(
                command.productId(),
                command.name().trim(),
                normalizedSlug,
                normalizeDescription(command.description()),
                command.brandId(),
                command.categoryId(),
                command.attributes(),
                ProductStatus.DRAFT,
                command.skus(),
                command.occurredAt()
        ));
    }

    @CommandHandler
    public void handle(UpdateProductCommand command) {
        assertMutable();
        validateIdentity(command.productId(), command.occurredAt());
        validateProduct(command.name(), command.description(), command.brandId(), command.categoryId(), command.skus());
        assertExistingSkuCodesUnchanged(command.skus());

        AggregateLifecycle.apply(new ProductUpdatedEvent(
                command.productId(),
                command.name().trim(),
                normalizeDescription(command.description()),
                command.brandId(),
                command.categoryId(),
                command.attributes(),
                command.skus(),
                command.occurredAt()
        ));
    }

    @CommandHandler
    public void handle(ChangeProductStatusCommand command) {
        validateIdentity(command.productId(), command.occurredAt());
        Objects.requireNonNull(command.status(), "Product status is required");
        if (status == command.status()) {
            return;
        }
        if (status == ProductStatus.ARCHIVED) {
            throw new IllegalStateException("Archived product cannot change status");
        }
        if (status == ProductStatus.DRAFT && command.status() != ProductStatus.ACTIVE
                && command.status() != ProductStatus.ARCHIVED) {
            throw new IllegalStateException("Invalid product status transition");
        }
        if (status == ProductStatus.ACTIVE && command.status() != ProductStatus.ARCHIVED) {
            throw new IllegalStateException("Active product can only be archived");
        }

        AggregateLifecycle.apply(new ProductStatusChangedEvent(
                command.productId(), command.status(), command.occurredAt()
        ));
    }

    @CommandHandler
    public void handle(SetProductMediaCommand command) {
        assertMutable();
        validateIdentity(command.productId(), command.occurredAt());
        if (command.media().size() > 10) {
            throw new IllegalArgumentException("Product cannot contain more than 10 media items");
        }
        String requiredPrefix = "catalog/products/" + productId + "/";
        HashSet<String> keys = new HashSet<>();
        HashSet<Integer> orders = new HashSet<>();
        for (ProductMedia item : command.media()) {
            Objects.requireNonNull(item, "Product media item is required");
            if (!item.objectKey().startsWith(requiredPrefix)) {
                throw new IllegalArgumentException("Media object key does not belong to product");
            }
            if (!keys.add(item.objectKey()) || !orders.add(item.sortOrder())) {
                throw new IllegalArgumentException("Media object keys and sort orders must be unique");
            }
        }
        AggregateLifecycle.apply(new ProductMediaSetEvent(
                productId, command.media(), command.occurredAt()
        ));
    }

    @EventSourcingHandler
    public void on(ProductCreatedEvent event) {
        productId = event.productId();
        name = event.name();
        slug = event.slug();
        description = event.description();
        brandId = event.brandId();
        categoryId = event.categoryId();
        attributes = event.attributes();
        status = event.status();
        skus = event.skus();
        media = List.of();
    }

    @EventSourcingHandler
    public void on(ProductUpdatedEvent event) {
        name = event.name();
        description = event.description();
        brandId = event.brandId();
        categoryId = event.categoryId();
        attributes = event.attributes();
        skus = event.skus();
    }

    @EventSourcingHandler
    public void on(ProductStatusChangedEvent event) {
        status = event.status();
    }

    @EventSourcingHandler
    public void on(ProductMediaSetEvent event) {
        media = event.media();
    }

    private void assertMutable() {
        if (status == ProductStatus.ARCHIVED) {
            throw new IllegalStateException("Archived product cannot be updated");
        }
    }

    private void assertExistingSkuCodesUnchanged(List<ProductSku> updatedSkus) {
        Map<UUID, String> existingCodes = skus.stream()
                .collect(java.util.stream.Collectors.toMap(ProductSku::skuId, ProductSku::code));
        for (ProductSku updated : updatedSkus) {
            String existingCode = existingCodes.get(updated.skuId());
            if (existingCode != null && !existingCode.equals(updated.code())) {
                throw new IllegalStateException("SKU code is immutable once created: " + existingCode);
            }
        }
    }

    private static void validateIdentity(UUID productId, Instant occurredAt) {
        Objects.requireNonNull(productId, "Product id is required");
        Objects.requireNonNull(occurredAt, "Occurred time is required");
    }

    private static void validateProduct(
            String name,
            String description,
            UUID brandId,
            UUID categoryId,
            List<ProductSku> skus
    ) {
        requireText(name, "Product name");
        normalizeDescription(description);
        Objects.requireNonNull(brandId, "Brand id is required");
        Objects.requireNonNull(categoryId, "Category id is required");
        Objects.requireNonNull(skus, "Product SKUs are required");
        if (skus.isEmpty()) {
            throw new IllegalArgumentException("Product must contain at least one SKU");
        }
        HashSet<String> uniqueCodes = new HashSet<>();
        for (ProductSku sku : skus) {
            Objects.requireNonNull(sku, "Product SKU is required");
            if (!uniqueCodes.add(sku.code())) {
                throw new IllegalArgumentException("SKU codes must be unique within a product");
            }
        }
    }

    private static String normalizeDescription(String value) {
        return value == null ? "" : value.trim();
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value.trim();
    }
}
