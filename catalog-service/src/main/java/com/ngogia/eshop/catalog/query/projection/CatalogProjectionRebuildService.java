package com.ngogia.eshop.catalog.query.projection;

import com.mongodb.MongoNamespace;
import com.mongodb.client.model.RenameCollectionOptions;
import com.ngogia.eshop.catalog.command.event.ProductCreatedEvent;
import com.ngogia.eshop.catalog.command.event.ProductMediaSetEvent;
import com.ngogia.eshop.catalog.command.event.ProductStatusChangedEvent;
import com.ngogia.eshop.catalog.command.event.ProductUpdatedEvent;
import com.ngogia.eshop.catalog.command.event.TaxonomyCreatedEvent;
import com.ngogia.eshop.catalog.command.event.TaxonomyStatusChangedEvent;
import com.ngogia.eshop.catalog.command.event.TaxonomyUpdatedEvent;
import com.ngogia.eshop.catalog.command.model.ProductSku;
import com.ngogia.eshop.catalog.query.data.ProductView;
import com.ngogia.eshop.catalog.query.data.TaxonomyView;
import com.ngogia.eshop.catalog.query.model.ProjectionRebuildResponse;
import org.axonframework.config.EventProcessingConfiguration;
import org.axonframework.eventhandling.DomainEventMessage;
import org.axonframework.eventhandling.EventProcessor;
import org.axonframework.eventhandling.TrackingToken;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

@Service
public class CatalogProjectionRebuildService {
    private static final String PRODUCT_PROCESSOR = "catalog-product-projection";
    private static final String TAXONOMY_PROCESSOR = "catalog-taxonomy-projection";
    private static final String PRODUCT_COLLECTION = "product_views";
    private static final String TAXONOMY_COLLECTION = "taxonomy_views";

    private final EventStore eventStore;
    private final EventProcessingConfiguration eventProcessing;
    private final MongoTemplate mongo;
    private final ReentrantLock rebuildLock = new ReentrantLock();

    public CatalogProjectionRebuildService(
            EventStore eventStore,
            EventProcessingConfiguration eventProcessing,
            MongoTemplate mongo
    ) {
        this.eventStore = eventStore;
        this.eventProcessing = eventProcessing;
        this.mongo = mongo;
    }

    public ProjectionRebuildResponse rebuild() {
        if (!rebuildLock.tryLock()) {
            throw new IllegalStateException("Catalog projection rebuild is already running");
        }
        Map<EventProcessor, Boolean> processors = processors();
        String suffix = UUID.randomUUID().toString().replace("-", "");
        String productShadow = PRODUCT_COLLECTION + "_shadow_" + suffix;
        String taxonomyShadow = TAXONOMY_COLLECTION + "_shadow_" + suffix;
        try {
            processors.forEach((processor, running) -> {
                if (running) processor.shutDown();
            });
            TrackingToken tail = eventStore.createTailToken();
            ReplayState state = replayUntil(tail);
            writeShadow(productShadow, taxonomyShadow, state);
            swapBoth(productShadow, taxonomyShadow, suffix);
            return new ProjectionRebuildResponse(
                    state.products.size(), state.taxonomies.size(), state.replayedEvents
            );
        } finally {
            dropIfExists(productShadow);
            dropIfExists(taxonomyShadow);
            processors.forEach((processor, wasRunning) -> {
                if (wasRunning && !processor.isRunning()) processor.start();
            });
            rebuildLock.unlock();
        }
    }

    private ReplayState replayUntil(TrackingToken tail) {
        ReplayState state = new ReplayState();
        if (tail == null) return state;
        try (var stream = eventStore.openStream(null)) {
            while (stream.hasNextAvailable(5, TimeUnit.SECONDS)) {
                var tracked = stream.nextAvailable();
                if (tracked instanceof DomainEventMessage<?> domain) {
                    apply(state, domain.getPayload(), domain.getSequenceNumber());
                    state.replayedEvents++;
                }
                if (tracked.trackingToken().samePositionAs(tail)) break;
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Projection rebuild was interrupted", exception);
        }
        return state;
    }

    void apply(ReplayState state, Object payload, long version) {
        if (payload instanceof ProductCreatedEvent event) {
            state.products.put(event.productId(), new ProductView(
                    event.productId(), event.name(), event.slug(), event.description(), event.brandId(),
                    event.categoryId(), event.attributes(), event.status(), toSkuViews(event.skus()), List.of(),
                    min(event.skus()), max(event.skus()), version, event.occurredAt(), event.occurredAt()
            ));
        } else if (payload instanceof ProductUpdatedEvent event) {
            ProductView old = requiredProduct(state, event.productId());
            state.products.put(event.productId(), new ProductView(
                    old.productId(), event.name(), old.slug(), event.description(), event.brandId(), event.categoryId(),
                    event.attributes(), old.status(), toSkuViews(event.skus()), old.media(), min(event.skus()),
                    max(event.skus()), version, old.createdAt(), event.occurredAt()
            ));
        } else if (payload instanceof ProductStatusChangedEvent event) {
            ProductView old = requiredProduct(state, event.productId());
            state.products.put(event.productId(), new ProductView(
                    old.productId(), old.name(), old.slug(), old.description(), old.brandId(), old.categoryId(),
                    old.attributes(), event.status(), old.skus(), old.media(), old.minPrice(), old.maxPrice(), version,
                    old.createdAt(), event.occurredAt()
            ));
        } else if (payload instanceof ProductMediaSetEvent event) {
            ProductView old = requiredProduct(state, event.productId());
            state.products.put(event.productId(), new ProductView(
                    old.productId(), old.name(), old.slug(), old.description(), old.brandId(), old.categoryId(),
                    old.attributes(), old.status(), old.skus(), event.media().stream().map(item ->
                    new ProductView.MediaView(item.objectKey(), item.altText(), item.sortOrder())).toList(),
                    old.minPrice(), old.maxPrice(), version, old.createdAt(), event.occurredAt()
            ));
        } else if (payload instanceof TaxonomyCreatedEvent event) {
            state.taxonomies.put(event.taxonomyId(), new TaxonomyView(
                    event.taxonomyId(), event.type(), event.name(), event.slug(), event.status(), version,
                    event.occurredAt(), event.occurredAt()
            ));
        } else if (payload instanceof TaxonomyUpdatedEvent event) {
            TaxonomyView old = requiredTaxonomy(state, event.taxonomyId());
            state.taxonomies.put(event.taxonomyId(), new TaxonomyView(
                    old.taxonomyId(), old.type(), event.name(), old.slug(), old.status(), version,
                    old.createdAt(), event.occurredAt()
            ));
        } else if (payload instanceof TaxonomyStatusChangedEvent event) {
            TaxonomyView old = requiredTaxonomy(state, event.taxonomyId());
            state.taxonomies.put(event.taxonomyId(), new TaxonomyView(
                    old.taxonomyId(), old.type(), old.name(), old.slug(), event.status(), version,
                    old.createdAt(), event.occurredAt()
            ));
        }
    }

    private void writeShadow(String productShadow, String taxonomyShadow, ReplayState state) {
        mongo.createCollection(productShadow);
        mongo.createCollection(taxonomyShadow);
        if (!state.products.isEmpty()) mongo.insert(state.products.values(), productShadow);
        if (!state.taxonomies.isEmpty()) mongo.insert(state.taxonomies.values(), taxonomyShadow);
        mongo.indexOps(productShadow).ensureIndex(new Index().on("slug", Sort.Direction.ASC).unique());
        mongo.indexOps(productShadow).ensureIndex(new Index().on("status", Sort.Direction.ASC)
                .on("updatedAt", Sort.Direction.DESC));
        mongo.indexOps(productShadow).ensureIndex(new Index().on("brandId", Sort.Direction.ASC)
                .on("status", Sort.Direction.ASC));
        mongo.indexOps(productShadow).ensureIndex(new Index().on("categoryId", Sort.Direction.ASC)
                .on("status", Sort.Direction.ASC));
        mongo.indexOps(productShadow).ensureIndex(new Index().on("status", Sort.Direction.ASC)
                .on("minPrice", Sort.Direction.ASC));
        mongo.indexOps(taxonomyShadow).ensureIndex(new Index().on("type", Sort.Direction.ASC)
                .on("slug", Sort.Direction.ASC).unique());
        mongo.indexOps(taxonomyShadow).ensureIndex(new Index().on("type", Sort.Direction.ASC)
                .on("status", Sort.Direction.ASC).on("name", Sort.Direction.ASC));
    }

    private void swapBoth(String productShadow, String taxonomyShadow, String suffix) {
        String productBackup = PRODUCT_COLLECTION + "_backup_" + suffix;
        String taxonomyBackup = TAXONOMY_COLLECTION + "_backup_" + suffix;
        boolean productSwapped = false;
        boolean taxonomySwapped = false;
        try {
            swap(PRODUCT_COLLECTION, productShadow, productBackup);
            productSwapped = true;
            swap(TAXONOMY_COLLECTION, taxonomyShadow, taxonomyBackup);
            taxonomySwapped = true;
        } catch (RuntimeException exception) {
            if (taxonomySwapped) restore(TAXONOMY_COLLECTION, taxonomyBackup);
            if (productSwapped) restore(PRODUCT_COLLECTION, productBackup);
            throw exception;
        }
        dropIfExists(productBackup);
        dropIfExists(taxonomyBackup);
    }

    void swap(String live, String shadow, String backup) {
        boolean hadLive = mongo.collectionExists(live);
        if (hadLive) rename(live, backup, true);
        try {
            rename(shadow, live, true);
        } catch (RuntimeException exception) {
            if (hadLive && mongo.collectionExists(backup)) rename(backup, live, true);
            throw exception;
        }
    }

    private void restore(String live, String backup) {
        dropIfExists(live);
        if (mongo.collectionExists(backup)) rename(backup, live, true);
    }

    private void rename(String source, String target, boolean dropTarget) {
        mongo.getCollection(source).renameCollection(
                new MongoNamespace(mongo.getDb().getName(), target),
                new RenameCollectionOptions().dropTarget(dropTarget)
        );
    }

    private void dropIfExists(String name) {
        if (mongo.collectionExists(name)) mongo.dropCollection(name);
    }

    private Map<EventProcessor, Boolean> processors() {
        Map<EventProcessor, Boolean> result = new LinkedHashMap<>();
        EventProcessor product = requiredProcessor(PRODUCT_PROCESSOR);
        EventProcessor taxonomy = requiredProcessor(TAXONOMY_PROCESSOR);
        result.put(product, product.isRunning());
        result.put(taxonomy, taxonomy.isRunning());
        return result;
    }

    private EventProcessor requiredProcessor(String name) {
        return eventProcessing.eventProcessor(name)
                .orElseThrow(() -> new IllegalStateException("Missing event processor: " + name));
    }

    private static ProductView requiredProduct(ReplayState state, UUID id) {
        ProductView value = state.products.get(id);
        if (value == null) throw new IllegalStateException("Missing ProductCreatedEvent for " + id);
        return value;
    }

    private static TaxonomyView requiredTaxonomy(ReplayState state, UUID id) {
        TaxonomyView value = state.taxonomies.get(id);
        if (value == null) throw new IllegalStateException("Missing TaxonomyCreatedEvent for " + id);
        return value;
    }

    private static List<ProductView.SkuView> toSkuViews(List<ProductSku> skus) {
        return skus.stream().map(sku -> new ProductView.SkuView(
                sku.skuId(), sku.code(), sku.optionValues(), sku.priceAmount(), sku.currency()
        )).toList();
    }

    private static long min(List<ProductSku> skus) {
        return skus.stream().mapToLong(ProductSku::priceAmount).min().orElse(0);
    }

    private static long max(List<ProductSku> skus) {
        return skus.stream().mapToLong(ProductSku::priceAmount).max().orElse(0);
    }

    static final class ReplayState {
        private final Map<UUID, ProductView> products = new LinkedHashMap<>();
        private final Map<UUID, TaxonomyView> taxonomies = new LinkedHashMap<>();
        private long replayedEvents;

        Map<UUID, ProductView> products() {
            return products;
        }

        Map<UUID, TaxonomyView> taxonomies() {
            return taxonomies;
        }
    }
}
