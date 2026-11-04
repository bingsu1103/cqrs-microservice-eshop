package com.ngogia.eshop.catalog.query.projection;

import com.ngogia.eshop.catalog.command.event.ProductCreatedEvent;
import com.ngogia.eshop.catalog.command.event.ProductStatusChangedEvent;
import com.ngogia.eshop.catalog.command.event.ProductUpdatedEvent;
import com.ngogia.eshop.catalog.command.event.ProductMediaSetEvent;
import com.ngogia.eshop.catalog.command.model.ProductSku;
import com.ngogia.eshop.catalog.query.data.ProductView;
import com.ngogia.eshop.catalog.query.data.ProductViewRepository;
import com.ngogia.eshop.catalog.query.model.ProductResponse;
import com.ngogia.eshop.catalog.query.model.ProductPageResponse;
import com.ngogia.eshop.catalog.query.data.ProductSearchCriteria;
import com.ngogia.eshop.catalog.query.queries.GetProductByIdQuery;
import com.ngogia.eshop.catalog.query.queries.GetProductBySlugQuery;
import com.ngogia.eshop.catalog.query.queries.ListProductsQuery;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.eventhandling.SequenceNumber;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@ProcessingGroup("catalog-product-projection")
public class ProductProjection {

    private final ProductViewRepository repository;

    public ProductProjection(ProductViewRepository repository) {
        this.repository = repository;
    }

    @EventHandler
    public void on(ProductCreatedEvent event, @SequenceNumber long sequenceNumber) {
        if (repository.existsById(event.productId())) {
            return;
        }
        repository.save(new ProductView(
                event.productId(),
                event.name(),
                event.slug(),
                event.description(),
                event.brandId(),
                event.categoryId(),
                event.attributes(),
                event.status(),
                event.skus().stream().map(ProductProjection::toSkuView).toList(),
                List.of(),
                minimumPrice(event.skus()),
                maximumPrice(event.skus()),
                sequenceNumber,
                event.occurredAt(),
                event.occurredAt()
        ));
    }

    @EventHandler
    public void on(ProductUpdatedEvent event, @SequenceNumber long sequenceNumber) {
        ProductView current = requiredView(event.productId());
        if (current.aggregateVersion() >= sequenceNumber) {
            return;
        }
        repository.save(new ProductView(
                current.productId(),
                event.name(),
                current.slug(),
                event.description(),
                event.brandId(),
                event.categoryId(),
                event.attributes(),
                current.status(),
                event.skus().stream().map(ProductProjection::toSkuView).toList(),
                current.media(),
                minimumPrice(event.skus()),
                maximumPrice(event.skus()),
                sequenceNumber,
                current.createdAt(),
                event.occurredAt()
        ));
    }

    @EventHandler
    public void on(ProductStatusChangedEvent event, @SequenceNumber long sequenceNumber) {
        ProductView current = requiredView(event.productId());
        if (current.aggregateVersion() >= sequenceNumber) {
            return;
        }
        repository.save(new ProductView(
                current.productId(), current.name(), current.slug(), current.description(),
                current.brandId(), current.categoryId(), current.attributes(), event.status(),
                current.skus(), current.media(), current.minPrice(), current.maxPrice(),
                sequenceNumber, current.createdAt(), event.occurredAt()
        ));
    }

    @EventHandler
    public void on(ProductMediaSetEvent event, @SequenceNumber long sequenceNumber) {
        ProductView current = requiredView(event.productId());
        if (current.aggregateVersion() >= sequenceNumber) {
            return;
        }
        repository.save(new ProductView(
                current.productId(), current.name(), current.slug(), current.description(),
                current.brandId(), current.categoryId(), current.attributes(), current.status(), current.skus(),
                event.media().stream().map(item -> new ProductView.MediaView(
                        item.objectKey(), item.altText(), item.sortOrder()
                )).toList(),
                current.minPrice(), current.maxPrice(), sequenceNumber, current.createdAt(), event.occurredAt()
        ));
    }

    @QueryHandler
    public Optional<ProductResponse> handle(GetProductByIdQuery query) {
        return (query.requiredStatus() == null
                ? repository.findById(query.productId())
                : repository.findByProductIdAndStatus(query.productId(), query.requiredStatus()))
                .map(ProductResponse::from);
    }

    @QueryHandler
    public Optional<ProductResponse> handle(GetProductBySlugQuery query) {
        return (query.requiredStatus() == null
                ? repository.findBySlug(query.slug())
                : repository.findBySlugAndStatus(query.slug(), query.requiredStatus()))
                .map(ProductResponse::from);
    }

    @QueryHandler
    public ProductPageResponse handle(ListProductsQuery query) {
        return ProductPageResponse.from(repository.search(new ProductSearchCriteria(
                query.status(), query.brandId(), query.categoryId(), query.minPrice(), query.maxPrice(),
                query.keyword(), query.page(), query.size(), query.sort()
        )));
    }

    private ProductView requiredView(java.util.UUID productId) {
        return repository.findById(productId)
                .orElseThrow(() -> new IllegalStateException("Product projection is missing: " + productId));
    }

    private static ProductView.SkuView toSkuView(ProductSku sku) {
        return new ProductView.SkuView(
                sku.skuId(), sku.code(), sku.optionValues(), sku.priceAmount(), sku.currency()
        );
    }

    private static long minimumPrice(List<ProductSku> skus) {
        return skus.stream().mapToLong(ProductSku::priceAmount).min().orElse(0);
    }

    private static long maximumPrice(List<ProductSku> skus) {
        return skus.stream().mapToLong(ProductSku::priceAmount).max().orElse(0);
    }
}
