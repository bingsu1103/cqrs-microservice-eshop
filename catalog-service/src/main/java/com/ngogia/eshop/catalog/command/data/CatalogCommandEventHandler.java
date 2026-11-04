package com.ngogia.eshop.catalog.command.data;

import com.ngogia.eshop.catalog.command.event.ProductCreatedEvent;
import com.ngogia.eshop.catalog.command.event.ProductStatusChangedEvent;
import com.ngogia.eshop.catalog.command.event.ProductUpdatedEvent;
import com.ngogia.eshop.catalog.command.event.ProductMediaSetEvent;
import com.ngogia.eshop.catalog.command.event.TaxonomyCreatedEvent;
import com.ngogia.eshop.catalog.command.event.TaxonomyStatusChangedEvent;
import com.ngogia.eshop.catalog.command.event.TaxonomyUpdatedEvent;
import com.ngogia.eshop.catalog.command.model.CatalogIntegrationEventV1;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.serialization.Serializer;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Component
@ProcessingGroup("catalog-command-side")
public class CatalogCommandEventHandler {

    private static final String PRODUCT_CREATED = "catalog.product.created.v1";
    private static final String PRODUCT_UPDATED = "catalog.product.updated.v1";
    private static final String PRODUCT_STATUS_CHANGED = "catalog.product.status-changed.v1";
    private static final String PRODUCT_MEDIA_SET = "catalog.product.media-set.v1";
    private static final String TAXONOMY_CREATED = "catalog.taxonomy.created.v1";
    private static final String TAXONOMY_UPDATED = "catalog.taxonomy.updated.v1";
    private static final String TAXONOMY_STATUS_CHANGED = "catalog.taxonomy.status-changed.v1";

    private final CatalogOutboxRepository outboxRepository;
    private final CatalogTaxonomyStateRepository taxonomyStateRepository;
    private final Serializer eventSerializer;
    private final String topic;

    public CatalogCommandEventHandler(
            CatalogOutboxRepository outboxRepository,
            CatalogTaxonomyStateRepository taxonomyStateRepository,
            @Qualifier("eventSerializer") Serializer eventSerializer,
            @Value("${eshop.outbox.relay.topic}") String topic
    ) {
        this.outboxRepository = outboxRepository;
        this.taxonomyStateRepository = taxonomyStateRepository;
        this.eventSerializer = eventSerializer;
        this.topic = topic;
    }

    @EventHandler
    public void on(ProductCreatedEvent event) {
        writeOutbox(PRODUCT_CREATED, event.productId(), event.occurredAt(), Map.of(
                "name", event.name(),
                "slug", event.slug(),
                "description", event.description(),
                "brandId", event.brandId(),
                "categoryId", event.categoryId(),
                "attributes", event.attributes(),
                "status", event.status(),
                "skus", event.skus()
        ));
    }

    @EventHandler
    public void on(ProductUpdatedEvent event) {
        writeOutbox(PRODUCT_UPDATED, event.productId(), event.occurredAt(), Map.of(
                "name", event.name(),
                "description", event.description(),
                "brandId", event.brandId(),
                "categoryId", event.categoryId(),
                "attributes", event.attributes(),
                "skus", event.skus()
        ));
    }

    @EventHandler
    public void on(ProductStatusChangedEvent event) {
        writeOutbox(PRODUCT_STATUS_CHANGED, event.productId(), event.occurredAt(), Map.of(
                "status", event.status()
        ));
    }

    @EventHandler
    public void on(ProductMediaSetEvent event) {
        writeOutbox(PRODUCT_MEDIA_SET, event.productId(), event.occurredAt(), Map.of(
                "media", event.media()
        ));
    }

    @EventHandler
    public void on(TaxonomyCreatedEvent event) {
        taxonomyStateRepository.save(new CatalogTaxonomyState(
                event.taxonomyId(), event.type(), event.status()
        ));
        writeOutbox(TAXONOMY_CREATED, event.taxonomyId(), event.occurredAt(), Map.of(
                "type", event.type(), "name", event.name(), "slug", event.slug(), "status", event.status()
        ), "Taxonomy");
    }

    @EventHandler
    public void on(TaxonomyUpdatedEvent event) {
        writeOutbox(TAXONOMY_UPDATED, event.taxonomyId(), event.occurredAt(), Map.of(
                "type", event.type(), "name", event.name()
        ), "Taxonomy");
    }

    @EventHandler
    public void on(TaxonomyStatusChangedEvent event) {
        CatalogTaxonomyState state = taxonomyStateRepository.findById(event.taxonomyId())
                .orElseThrow(() -> new IllegalStateException("Taxonomy command state is missing"));
        state.changeStatus(event.status());
        writeOutbox(TAXONOMY_STATUS_CHANGED, event.taxonomyId(), event.occurredAt(), Map.of(
                "type", event.type(), "status", event.status()
        ), "Taxonomy");
    }

    private void writeOutbox(String eventType, UUID productId, Instant occurredAt, Map<String, Object> data) {
        writeOutbox(eventType, productId, occurredAt, data, "Product");
    }

    private void writeOutbox(
            String eventType,
            UUID aggregateId,
            Instant occurredAt,
            Map<String, Object> data,
            String aggregateType
    ) {
        UUID eventId = UUID.randomUUID();
        CatalogIntegrationEventV1 integrationEvent = new CatalogIntegrationEventV1(
                eventId, eventType, aggregateId, occurredAt, data
        );
        String payload = eventSerializer.serialize(integrationEvent, String.class).getData();
        outboxRepository.save(new CatalogOutboxEvent(
                eventId, aggregateId, aggregateType, eventType, topic, payload, occurredAt
        ));
    }
}
