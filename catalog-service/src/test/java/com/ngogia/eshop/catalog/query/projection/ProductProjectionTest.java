package com.ngogia.eshop.catalog.query.projection;

import com.ngogia.eshop.catalog.command.event.ProductCreatedEvent;
import com.ngogia.eshop.catalog.command.event.ProductStatusChangedEvent;
import com.ngogia.eshop.catalog.command.event.ProductUpdatedEvent;
import com.ngogia.eshop.catalog.command.event.ProductMediaSetEvent;
import com.ngogia.eshop.catalog.command.model.ProductMedia;
import com.ngogia.eshop.catalog.command.model.ProductSku;
import com.ngogia.eshop.catalog.query.data.ProductView;
import com.ngogia.eshop.catalog.query.data.ProductViewRepository;
import com.ngogia.eshop.catalog.query.queries.GetProductByIdQuery;
import com.ngogia.eshop.catalog.query.queries.ListProductsQuery;
import com.ngogia.eshop.catalog.query.model.ProductSort;
import com.ngogia.eshop.catalog.query.data.ProductSearchCriteria;
import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductProjectionTest {

    private static final UUID PRODUCT_ID = UUID.randomUUID();
    private static final UUID BRAND_ID = UUID.randomUUID();
    private static final UUID CATEGORY_ID = UUID.randomUUID();
    private static final Instant TIME = Instant.parse("2026-11-04T00:00:00Z");

    @Mock
    private ProductViewRepository repository;

    private ProductProjection projection;

    @BeforeEach
    void setUp() {
        projection = new ProductProjection(repository);
    }

    @Test
    void createsMongoProjectionFromDomainEvent() {
        when(repository.existsById(PRODUCT_ID)).thenReturn(false);

        projection.on(createdEvent(), 0L);

        verify(repository).save(any(ProductView.class));
    }

    @Test
    void ignoresDuplicateCreationEvent() {
        when(repository.existsById(PRODUCT_ID)).thenReturn(true);

        projection.on(createdEvent(), 0L);

        verify(repository, never()).save(any());
    }

    @Test
    void updatesProjectionOnlyForNewerAggregateVersion() {
        ProductView current = view(ProductStatus.DRAFT, 0L);
        when(repository.findById(PRODUCT_ID)).thenReturn(Optional.of(current));

        projection.on(new ProductUpdatedEvent(
                PRODUCT_ID, "Keyboard Pro", "New", BRAND_ID, CATEGORY_ID,
                Map.of("layout", "75%"), List.of(sku()), TIME.plusSeconds(10)
        ), 1L);

        verify(repository).save(any(ProductView.class));
    }

    @Test
    void ignoresAlreadyAppliedStatusEvent() {
        when(repository.findById(PRODUCT_ID)).thenReturn(Optional.of(view(ProductStatus.ACTIVE, 2L)));

        projection.on(new ProductStatusChangedEvent(
                PRODUCT_ID, ProductStatus.ACTIVE, TIME.plusSeconds(10)
        ), 2L);

        verify(repository, never()).save(any());
    }

    @Test
    void appliesNewStatusEvent() {
        when(repository.findById(PRODUCT_ID)).thenReturn(Optional.of(view(ProductStatus.DRAFT, 0L)));

        projection.on(new ProductStatusChangedEvent(
                PRODUCT_ID, ProductStatus.ACTIVE, TIME.plusSeconds(10)
        ), 1L);

        verify(repository).save(any(ProductView.class));
    }

    @Test
    void projectsProductMedia() {
        when(repository.findById(PRODUCT_ID)).thenReturn(Optional.of(view(ProductStatus.DRAFT, 0L)));
        ProductMedia media = new ProductMedia(
                "catalog/products/" + PRODUCT_ID + "/front.webp", "Keyboard front", 0
        );

        projection.on(new ProductMediaSetEvent(PRODUCT_ID, List.of(media), TIME.plusSeconds(10)), 1L);

        verify(repository).save(any(ProductView.class));
    }

    @Test
    void answersQueriesFromMongoReadModel() {
        when(repository.findByProductIdAndStatus(PRODUCT_ID, ProductStatus.ACTIVE))
                .thenReturn(Optional.of(view(ProductStatus.ACTIVE, 1L)));
        when(repository.search(any(ProductSearchCriteria.class)))
                .thenReturn(new PageImpl<>(List.of(view(ProductStatus.ACTIVE, 1L))));

        assertThat(projection.handle(new GetProductByIdQuery(PRODUCT_ID, ProductStatus.ACTIVE)))
                .isPresent()
                .get()
                .extracting(response -> response.productId())
                .isEqualTo(PRODUCT_ID);
        assertThat(projection.handle(new ListProductsQuery(
                ProductStatus.ACTIVE, null, null, null, null, null, 0, 20, ProductSort.UPDATED_DESC
        )).items()).hasSize(1);
    }

    private ProductCreatedEvent createdEvent() {
        return new ProductCreatedEvent(
                PRODUCT_ID, "Keyboard", "keyboard", "", BRAND_ID, CATEGORY_ID,
                Map.of(), ProductStatus.DRAFT, List.of(sku()), TIME
        );
    }

    private ProductView view(ProductStatus status, long version) {
        return new ProductView(
                PRODUCT_ID, "Keyboard", "keyboard", "", BRAND_ID, CATEGORY_ID,
                Map.of(), status,
                List.of(new ProductView.SkuView(
                        sku().skuId(), sku().code(), sku().optionValues(), sku().priceAmount(), sku().currency()
                )), List.of(), 1_000_000, 1_000_000, version, TIME, TIME
        );
    }

    private ProductSku sku() {
        return new ProductSku(UUID.randomUUID(), "KB-X", Map.of(), 1_000_000, "VND");
    }
}
