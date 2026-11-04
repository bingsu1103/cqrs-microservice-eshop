package com.ngogia.eshop.inventory.event;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Entity
@Table(name = "inventory_outbox")
public class InventoryOutboxEvent {

    private static final int MAX_ATTEMPTS = 10;

    @Id
    private UUID id;
    @Column(name = "aggregate_id", nullable = false, updatable = false)
    private UUID aggregateId;
    @Column(name = "event_type", nullable = false, updatable = false)
    private String eventType;
    @Column(name = "event_version", nullable = false, updatable = false)
    private int eventVersion;
    @Column(nullable = false, updatable = false)
    private String topic;
    @Column(name = "correlation_id", nullable = false, updatable = false)
    private UUID correlationId;
    @Column(nullable = false, columnDefinition = "TEXT", updatable = false)
    private String payload;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OutboxStatus status;
    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;
    @Column(name = "available_at", nullable = false)
    private Instant availableAt;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "published_at")
    private Instant publishedAt;
    @Column(nullable = false)
    private int attempts;
    @Column(name = "last_error", length = 1000)
    private String lastError;

    protected InventoryOutboxEvent() {
    }

    public InventoryOutboxEvent(InventoryIntegrationEventV1 event, String topic, String payload) {
        this.id = event.eventId();
        this.aggregateId = event.aggregateId();
        this.eventType = event.eventType();
        this.eventVersion = event.eventVersion();
        this.topic = topic;
        this.correlationId = event.correlationId();
        this.payload = payload;
        this.status = OutboxStatus.PENDING;
        this.occurredAt = event.occurredAt();
        this.availableAt = event.occurredAt();
        this.createdAt = event.occurredAt();
    }

    public void markPublished(Instant now) {
        status = OutboxStatus.PUBLISHED;
        publishedAt = now;
        lastError = null;
    }

    public void markFailed(Instant now, String message) {
        attempts++;
        lastError = truncate(message);
        if (attempts >= MAX_ATTEMPTS) {
            status = OutboxStatus.DEAD;
        } else {
            availableAt = now.plus(Math.min(300, 1L << Math.min(attempts, 8)), ChronoUnit.SECONDS);
        }
    }

    private String truncate(String message) {
        if (message == null || message.isBlank()) return "Unknown Kafka publish failure";
        return message.length() <= 1000 ? message : message.substring(0, 1000);
    }

    public UUID getId() { return id; }
    public UUID getAggregateId() { return aggregateId; }
    public String getTopic() { return topic; }
    public String getPayload() { return payload; }
    public OutboxStatus getStatus() { return status; }
    public int getAttempts() { return attempts; }
    public Instant getAvailableAt() { return availableAt; }
}
