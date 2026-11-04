package com.ngogia.eshop.catalog.command.data;

import com.ngogia.eshop.catalog.command.event.ProductCreatedEvent;
import com.ngogia.eshop.catalog.command.event.ProductStatusChangedEvent;
import com.ngogia.eshop.catalog.command.event.ProductUpdatedEvent;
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

    private final CatalogOutboxRepository outboxRepository;
    private final Serializer eventSerializer;
    private final String topic;

    public CatalogCommandEventHandler(
            CatalogOutboxRepository outboxRepository,
            @Qualifier("eventSerializer") Serializer eventSerializer,
            @Value("${eshop.outbox.relay.topic}") String topic
    ) {
        this.outboxRepository = outboxRepository;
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

    private void writeOutbox(String eventType, UUID productId, Instant occurredAt, Map<String, Object> data) {
        UUID eventId = UUID.randomUUID();
        CatalogIntegrationEventV1 integrationEvent = new CatalogIntegrationEventV1(
                eventId, eventType, productId, occurredAt, data
        );
        String payload = eventSerializer.serialize(integrationEvent, String.class).getData();
        outboxRepository.save(new CatalogOutboxEvent(
                eventId, productId, eventType, topic, payload, occurredAt
        ));
    }
}
