package com.ngogia.eshop.order.integration;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "order_integration_inbox")
public class OrderIntegrationInbox {
    @Id
    @Column(name = "event_id", nullable = false, updatable = false)
    private UUID eventId;
    @Column(nullable = false, updatable = false)
    private String source;
    @Column(name = "event_type", nullable = false, updatable = false)
    private String eventType;
    @Column(name = "processed_at", nullable = false, updatable = false)
    private Instant processedAt;

    protected OrderIntegrationInbox() {}

    public OrderIntegrationInbox(UUID eventId, String source, String eventType, Instant processedAt) {
        this.eventId = eventId;
        this.source = source;
        this.eventType = eventType;
        this.processedAt = processedAt;
    }

    public UUID getEventId() { return eventId; }
}
