package com.ngogia.eshop.catalog.query.projection;

import com.ngogia.eshop.catalog.command.event.ProductCreatedEvent;
import com.ngogia.eshop.catalog.command.event.ProductStatusChangedEvent;
import com.ngogia.eshop.catalog.command.event.ProductUpdatedEvent;
import com.ngogia.eshop.catalog.command.model.ProductSku;
import com.ngogia.eshop.catalog.query.data.ProductView;
import com.ngogia.eshop.catalog.query.data.ProductViewRepository;
import com.ngogia.eshop.catalog.query.model.ProductResponse;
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
                current.skus(), sequenceNumber, current.createdAt(), event.occurredAt()
        ));
    }

    @QueryHandler
    public Optional<ProductResponse> handle(GetProductByIdQuery query) {
        return repository.findById(query.productId()).map(ProductResponse::from);
    }

    @QueryHandler
    public Optional<ProductResponse> handle(GetProductBySlugQuery query) {
        return repository.findBySlug(query.slug()).map(ProductResponse::from);
    }

    @QueryHandler
    public List<ProductResponse> handle(ListProductsQuery query) {
        return repository.findAllByStatusOrderByUpdatedAtDesc(query.status()).stream()
                .map(ProductResponse::from)
                .toList();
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
}
