package com.ngogia.eshop.catalog.query.projection;

import com.mongodb.MongoNamespace;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.RenameCollectionOptions;
import com.ngogia.eshop.catalog.command.event.ProductCreatedEvent;
import com.ngogia.eshop.catalog.command.event.ProductMediaSetEvent;
import com.ngogia.eshop.catalog.command.event.ProductStatusChangedEvent;
import com.ngogia.eshop.catalog.command.event.ProductUpdatedEvent;
import com.ngogia.eshop.catalog.command.event.TaxonomyCreatedEvent;
import com.ngogia.eshop.catalog.command.event.TaxonomyStatusChangedEvent;
import com.ngogia.eshop.catalog.command.event.TaxonomyUpdatedEvent;
import com.ngogia.eshop.catalog.command.model.ProductMedia;
import com.ngogia.eshop.catalog.command.model.ProductSku;
import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import com.ngogia.eshop.catalog.shared.model.TaxonomyType;
import org.axonframework.config.EventProcessingConfiguration;
import org.axonframework.eventhandling.EventProcessor;
import org.axonframework.eventhandling.GenericDomainEventMessage;
import org.axonframework.eventhandling.GenericTrackedDomainEventMessage;
import org.axonframework.eventhandling.GlobalSequenceTrackingToken;
import org.axonframework.eventhandling.TrackingEventStream;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.junit.jupiter.api.Test;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexOperations;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CatalogProjectionRebuildServiceTest {
    private static final UUID PRODUCT_ID = UUID.fromString("10000000-0000-0000-0000-000000000001");
    private static final UUID BRAND_ID = UUID.fromString("20000000-0000-0000-0000-000000000001");
    private static final UUID CATEGORY_ID = UUID.fromString("30000000-0000-0000-0000-000000000001");
    private static final Instant NOW = Instant.parse("2026-11-13T08:00:00Z");

    @Test
    void rebuildsBothShadowCollectionsAndRestartsProcessors() throws Exception {
        EventStore events = mock(EventStore.class);
        EventProcessingConfiguration processing = mock(EventProcessingConfiguration.class);
        EventProcessor productProcessor = mock(EventProcessor.class);
        EventProcessor taxonomyProcessor = mock(EventProcessor.class);
        TrackingEventStream stream = mock(TrackingEventStream.class);
        MongoTemplate mongo = mock(MongoTemplate.class);
        MongoDatabase database = mock(MongoDatabase.class);
        @SuppressWarnings("unchecked") MongoCollection<Document> collection = mock(MongoCollection.class);
        IndexOperations indexes = mock(IndexOperations.class);
        var token0 = new GlobalSequenceTrackingToken(0);
        var token1 = new GlobalSequenceTrackingToken(1);
        var product = new GenericTrackedDomainEventMessage<>(token0,
                new GenericDomainEventMessage<>("Product", PRODUCT_ID.toString(), 0, productCreated()));
        var taxonomy = new GenericTrackedDomainEventMessage<>(token1,
                new GenericDomainEventMessage<>("Taxonomy", BRAND_ID.toString(), 0, taxonomyCreated()));
        when(processing.eventProcessor("catalog-product-projection")).thenReturn(Optional.of(productProcessor));
        when(processing.eventProcessor("catalog-taxonomy-projection")).thenReturn(Optional.of(taxonomyProcessor));
        when(productProcessor.isRunning()).thenReturn(true, false);
        when(taxonomyProcessor.isRunning()).thenReturn(true, false);
        when(events.createTailToken()).thenReturn(token1);
        when(events.openStream(isNull())).thenReturn(stream);
        when(stream.hasNextAvailable(5, TimeUnit.SECONDS)).thenReturn(true, true);
        doReturn(product, taxonomy).when(stream).nextAvailable();
        when(mongo.indexOps(anyString())).thenReturn(indexes);
        when(mongo.getDb()).thenReturn(database);
        when(database.getName()).thenReturn("catalog_read");
        when(mongo.getCollection(anyString())).thenReturn(collection);

        var response = new CatalogProjectionRebuildService(events, processing, mongo).rebuild();

        assertThat(response.products()).isEqualTo(1);
        assertThat(response.taxonomies()).isEqualTo(1);
        assertThat(response.replayedEvents()).isEqualTo(2);
        verify(productProcessor).shutDown();
        verify(taxonomyProcessor).shutDown();
        verify(productProcessor).start();
        verify(taxonomyProcessor).start();
        verify(mongo, times(2)).insert(any(java.util.Collection.class), anyString());
    }

    @Test
    void replaysEveryProductAndTaxonomyTransition() {
        var service = new CatalogProjectionRebuildService(null, null, null);
        var state = new CatalogProjectionRebuildService.ReplayState();
        service.apply(state, productCreated(), 0);
        service.apply(state, new ProductUpdatedEvent(PRODUCT_ID, "Keyboard Pro", "Updated", BRAND_ID,
                CATEGORY_ID, Map.of("layout", "75%"), List.of(sku(100), sku(300)), NOW.plusSeconds(1)), 1);
        service.apply(state, new ProductStatusChangedEvent(PRODUCT_ID, ProductStatus.ARCHIVED,
                NOW.plusSeconds(2)), 2);
        service.apply(state, new ProductMediaSetEvent(PRODUCT_ID,
                List.of(new ProductMedia("products/keyboard.webp", "Keyboard", 0)), NOW.plusSeconds(3)), 3);
        service.apply(state, taxonomyCreated(), 0);
        service.apply(state, new TaxonomyUpdatedEvent(BRAND_ID, TaxonomyType.BRAND, "Acme Pro",
                NOW.plusSeconds(4)), 1);
        service.apply(state, new TaxonomyStatusChangedEvent(BRAND_ID, TaxonomyType.BRAND,
                ProductStatus.ARCHIVED, NOW.plusSeconds(5)), 2);

        var product = state.products().get(PRODUCT_ID);
        assertThat(product.name()).isEqualTo("Keyboard Pro");
        assertThat(product.status()).isEqualTo(ProductStatus.ARCHIVED);
        assertThat(product.minPrice()).isEqualTo(100);
        assertThat(product.maxPrice()).isEqualTo(300);
        assertThat(product.media()).singleElement().extracting("objectKey")
                .isEqualTo("products/keyboard.webp");
        var taxonomy = state.taxonomies().get(BRAND_ID);
        assertThat(taxonomy.name()).isEqualTo("Acme Pro");
        assertThat(taxonomy.slug()).isEqualTo("acme");
        assertThat(taxonomy.status()).isEqualTo(ProductStatus.ARCHIVED);
    }

    @Test
    void rejectsTransitionsWithoutCreationEvents() {
        var service = new CatalogProjectionRebuildService(null, null, null);
        var state = new CatalogProjectionRebuildService.ReplayState();
        assertThatThrownBy(() -> service.apply(state,
                new ProductStatusChangedEvent(PRODUCT_ID, ProductStatus.ACTIVE, NOW), 1))
                .hasMessageContaining("Missing ProductCreatedEvent");
        assertThatThrownBy(() -> service.apply(state,
                new TaxonomyUpdatedEvent(BRAND_ID, TaxonomyType.BRAND, "Missing", NOW), 1))
                .hasMessageContaining("Missing TaxonomyCreatedEvent");
    }

    @Test
    void reportsMissingProcessorAndReleasesLock() {
        EventProcessingConfiguration processing = mock(EventProcessingConfiguration.class);
        when(processing.eventProcessor("catalog-product-projection")).thenReturn(Optional.empty());
        var service = new CatalogProjectionRebuildService(mock(EventStore.class), processing,
                mock(MongoTemplate.class));

        assertThatThrownBy(service::rebuild).hasMessageContaining("Missing event processor");
        assertThatThrownBy(service::rebuild).hasMessageContaining("Missing event processor");
    }

    @Test
    void restoresLiveCollectionWhenShadowRenameFails() {
        MongoTemplate mongo = mock(MongoTemplate.class);
        MongoDatabase database = mock(MongoDatabase.class);
        MongoCollection<Document> live = mock(MongoCollection.class);
        MongoCollection<Document> shadow = mock(MongoCollection.class);
        MongoCollection<Document> backup = mock(MongoCollection.class);
        when(mongo.getDb()).thenReturn(database);
        when(database.getName()).thenReturn("catalog_read");
        when(mongo.collectionExists("live")).thenReturn(true);
        when(mongo.collectionExists("backup")).thenReturn(true);
        when(mongo.getCollection("live")).thenReturn(live);
        when(mongo.getCollection("shadow")).thenReturn(shadow);
        when(mongo.getCollection("backup")).thenReturn(backup);
        doThrow(new IllegalStateException("rename failed"))
                .when(shadow).renameCollection(any(MongoNamespace.class), any(RenameCollectionOptions.class));
        CatalogProjectionRebuildService service = new CatalogProjectionRebuildService(null, null, mongo);

        assertThatThrownBy(() -> service.swap("live", "shadow", "backup"))
                .hasMessage("rename failed");

        verify(backup).renameCollection(
                eq(new MongoNamespace("catalog_read", "live")),
                any(RenameCollectionOptions.class)
        );
    }

    private static ProductCreatedEvent productCreated() {
        return new ProductCreatedEvent(PRODUCT_ID, "Keyboard", "keyboard", "Description", BRAND_ID,
                CATEGORY_ID, Map.of("layout", "full"), ProductStatus.ACTIVE, List.of(sku(200)), NOW);
    }

    private static TaxonomyCreatedEvent taxonomyCreated() {
        return new TaxonomyCreatedEvent(BRAND_ID, TaxonomyType.BRAND, "Acme", "acme",
                ProductStatus.ACTIVE, NOW);
    }

    private static ProductSku sku(long price) {
        return new ProductSku(UUID.randomUUID(), "SKU-" + price, Map.of(), price, "VND");
    }
}
