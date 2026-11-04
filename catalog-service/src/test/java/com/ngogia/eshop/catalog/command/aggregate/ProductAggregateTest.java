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
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

class ProductAggregateTest {

    private static final UUID PRODUCT_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID BRAND_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID CATEGORY_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID SKU_ID = UUID.fromString("00000000-0000-0000-0000-000000000004");
    private static final Instant CREATED_AT = Instant.parse("2026-11-04T00:00:00Z");
    private static final Instant UPDATED_AT = Instant.parse("2026-11-04T01:00:00Z");

    private AggregateTestFixture<ProductAggregate> fixture;

    @BeforeEach
    void setUp() {
        fixture = new AggregateTestFixture<>(ProductAggregate.class);
    }

    @Test
    void createsDraftProduct() {
        fixture.givenNoPriorActivity()
                .when(createCommand())
                .expectSuccessfulHandlerExecution()
                .expectEvents(createdEvent());
    }

    @Test
    void updatesProductAfterRehydratingFromHistory() {
        ProductSku updatedSku = new ProductSku(SKU_ID, "KB-X", Map.of("switch", "blue"), 2_100_000, "VND");
        UpdateProductCommand command = new UpdateProductCommand(
                PRODUCT_ID, "Keyboard X2", "Updated", BRAND_ID, CATEGORY_ID,
                Map.of("layout", "75%"), List.of(updatedSku), UPDATED_AT
        );

        fixture.given(createdEvent())
                .when(command)
                .expectSuccessfulHandlerExecution()
                .expectEvents(new ProductUpdatedEvent(
                        PRODUCT_ID, "Keyboard X2", "Updated", BRAND_ID, CATEGORY_ID,
                        Map.of("layout", "75%"), List.of(updatedSku), UPDATED_AT
                ));
    }

    @Test
    void rejectsChangingCodeOfExistingSku() {
        ProductSku renamedSku = new ProductSku(
                SKU_ID, "KB-X-RENAMED", Map.of("switch", "brown"), 1_990_000, "VND"
        );

        fixture.given(createdEvent())
                .when(new UpdateProductCommand(
                        PRODUCT_ID, "Keyboard X", "", BRAND_ID, CATEGORY_ID,
                        Map.of(), List.of(renamedSku), UPDATED_AT
                ))
                .expectException(IllegalStateException.class)
                .expectExceptionMessage("SKU code is immutable once created: KB-X");
    }

    @Test
    void activatesDraftProduct() {
        fixture.given(createdEvent())
                .when(new ChangeProductStatusCommand(PRODUCT_ID, ProductStatus.ACTIVE, UPDATED_AT))
                .expectSuccessfulHandlerExecution()
                .expectEvents(new ProductStatusChangedEvent(PRODUCT_ID, ProductStatus.ACTIVE, UPDATED_AT));
    }

    @Test
    void rejectsUpdatingArchivedProduct() {
        fixture.given(
                        createdEvent(),
                        new ProductStatusChangedEvent(PRODUCT_ID, ProductStatus.ARCHIVED, UPDATED_AT)
                )
                .when(new UpdateProductCommand(
                        PRODUCT_ID, "Keyboard", "", BRAND_ID, CATEGORY_ID,
                        Map.of(), List.of(sku()), UPDATED_AT
                ))
                .expectException(IllegalStateException.class)
                .expectExceptionMessage("Archived product cannot be updated");
    }

    @Test
    void rejectsDuplicateSkuCodes() {
        ProductSku duplicate = new ProductSku(UUID.randomUUID(), "kb-x", Map.of(), 1, "VND");
        CreateProductCommand invalid = new CreateProductCommand(
                PRODUCT_ID, "Keyboard", "keyboard", "", BRAND_ID, CATEGORY_ID,
                Map.of(), List.of(sku(), duplicate), CREATED_AT
        );

        fixture.givenNoPriorActivity()
                .when(invalid)
                .expectException(IllegalArgumentException.class)
                .expectExceptionMessage("SKU codes must be unique within a product");
    }

    @Test
    void rejectsInvalidSlugAndMissingSkus() {
        CreateProductCommand invalidSlug = new CreateProductCommand(
                PRODUCT_ID, "Keyboard", "Keyboard X", "", BRAND_ID, CATEGORY_ID,
                Map.of(), List.of(sku()), CREATED_AT
        );
        fixture.givenNoPriorActivity()
                .when(invalidSlug)
                .expectException(IllegalArgumentException.class)
                .expectExceptionMessage("Product slug must use lowercase letters, numbers and hyphens");

        fixture = new AggregateTestFixture<>(ProductAggregate.class);
        CreateProductCommand missingSkus = new CreateProductCommand(
                PRODUCT_ID, "Keyboard", "keyboard", "", BRAND_ID, CATEGORY_ID,
                Map.of(), List.of(), CREATED_AT
        );
        fixture.givenNoPriorActivity()
                .when(missingSkus)
                .expectException(IllegalArgumentException.class)
                .expectExceptionMessage("Product must contain at least one SKU");
    }

    @Test
    void ignoresStatusCommandWhenStatusIsUnchanged() {
        fixture.given(createdEvent())
                .when(new ChangeProductStatusCommand(PRODUCT_ID, ProductStatus.DRAFT, UPDATED_AT))
                .expectSuccessfulHandlerExecution()
                .expectNoEvents();
    }

    @Test
    void rejectsInvalidTransitionFromActiveAndAnyTransitionFromArchived() {
        ProductStatusChangedEvent activated = new ProductStatusChangedEvent(
                PRODUCT_ID, ProductStatus.ACTIVE, UPDATED_AT
        );
        fixture.given(createdEvent(), activated)
                .when(new ChangeProductStatusCommand(PRODUCT_ID, ProductStatus.DRAFT, UPDATED_AT))
                .expectException(IllegalStateException.class)
                .expectExceptionMessage("Active product can only be archived");

        fixture = new AggregateTestFixture<>(ProductAggregate.class);
        fixture.given(
                        createdEvent(),
                        new ProductStatusChangedEvent(PRODUCT_ID, ProductStatus.ARCHIVED, UPDATED_AT)
                )
                .when(new ChangeProductStatusCommand(PRODUCT_ID, ProductStatus.ACTIVE, UPDATED_AT))
                .expectException(IllegalStateException.class)
                .expectExceptionMessage("Archived product cannot change status");
    }

    @Test
    void setsOwnedMediaAndRejectsForeignObjectKey() {
        ProductMedia media = new ProductMedia(
                "catalog/products/" + PRODUCT_ID + "/front.webp", "Keyboard front", 0
        );
        fixture.given(createdEvent())
                .when(new SetProductMediaCommand(PRODUCT_ID, List.of(media), UPDATED_AT))
                .expectEvents(new ProductMediaSetEvent(PRODUCT_ID, List.of(media), UPDATED_AT));

        fixture.given(createdEvent())
                .when(new SetProductMediaCommand(PRODUCT_ID, List.of(
                        new ProductMedia("catalog/products/other/front.webp", "Foreign", 0)
                ), UPDATED_AT))
                .expectExceptionMessage("Media object key does not belong to product");
    }

    private CreateProductCommand createCommand() {
        return new CreateProductCommand(
                PRODUCT_ID, " Keyboard X ", "keyboard-x", null, BRAND_ID, CATEGORY_ID,
                Map.of("layout", "TKL"), List.of(sku()), CREATED_AT
        );
    }

    private ProductCreatedEvent createdEvent() {
        return new ProductCreatedEvent(
                PRODUCT_ID, "Keyboard X", "keyboard-x", "", BRAND_ID, CATEGORY_ID,
                Map.of("layout", "TKL"), ProductStatus.DRAFT, List.of(sku()), CREATED_AT
        );
    }

    private ProductSku sku() {
        return new ProductSku(SKU_ID, "KB-X", Map.of("switch", "brown"), 1_990_000, "VND");
    }
}
