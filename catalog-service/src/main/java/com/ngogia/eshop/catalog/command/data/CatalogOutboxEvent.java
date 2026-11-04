package com.ngogia.eshop.catalog.command.data;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "catalog_outbox")
public class CatalogOutboxEvent {

    private static final int MAX_ATTEMPTS = 10;

    @Id
    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @Column(name = "aggregate_id", nullable = false)
    private UUID aggregateId;

    @Column(name = "aggregate_type", length = 80, nullable = false)
    private String aggregateType;

    @Column(name = "event_type", length = 160, nullable = false)
    private String eventType;

    @Column(name = "topic", length = 160, nullable = false)
    private String topic;

    @Column(name = "payload", columnDefinition = "TEXT", nullable = false)
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20, nullable = false)
    private OutboxStatus status;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "available_at", nullable = false)
    private Instant availableAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "last_error", length = 1000)
    private String lastError;

    protected CatalogOutboxEvent() {
        // Required by JPA.
    }

    public CatalogOutboxEvent(
            UUID eventId,
            UUID aggregateId,
            String eventType,
            String topic,
            String payload,
            Instant occurredAt
    ) {
        this(eventId, aggregateId, "Product", eventType, topic, payload, occurredAt);
    }

    public CatalogOutboxEvent(
            UUID eventId,
            UUID aggregateId,
            String aggregateType,
            String eventType,
            String topic,
            String payload,
            Instant occurredAt
    ) {
        this.eventId = Objects.requireNonNull(eventId, "Event id is required");
        this.aggregateId = Objects.requireNonNull(aggregateId, "Aggregate id is required");
        this.aggregateType = Objects.requireNonNull(aggregateType, "Aggregate type is required");
        this.eventType = Objects.requireNonNull(eventType, "Event type is required");
        this.topic = Objects.requireNonNull(topic, "Topic is required");
        this.payload = Objects.requireNonNull(payload, "Payload is required");
        this.status = OutboxStatus.PENDING;
        this.occurredAt = Objects.requireNonNull(occurredAt, "Occurred time is required");
        this.availableAt = occurredAt;
        this.createdAt = occurredAt;
    }

    public void markPublished(Instant now) {
        status = OutboxStatus.PUBLISHED;
        publishedAt = Objects.requireNonNull(now, "Published time is required");
        lastError = null;
    }

    public void markFailed(Instant now, String error) {
        attempts++;
        lastError = truncate(error);
        if (attempts >= MAX_ATTEMPTS) {
            status = OutboxStatus.DEAD;
            return;
        }
        long delaySeconds = Math.min(300, 1L << Math.min(attempts, 8));
        availableAt = now.plus(delaySeconds, ChronoUnit.SECONDS);
    }

    public UUID eventId() { return eventId; }
    public UUID aggregateId() { return aggregateId; }
    public String eventType() { return eventType; }
    public String topic() { return topic; }
    public String payload() { return payload; }
    public OutboxStatus status() { return status; }
    public int attempts() { return attempts; }
    public Instant availableAt() { return availableAt; }

    private static String truncate(String value) {
        if (value == null || value.isBlank()) {
            return "Unknown Kafka publish failure";
        }
        return value.length() <= 1000 ? value : value.substring(0, 1000);
    }
}
