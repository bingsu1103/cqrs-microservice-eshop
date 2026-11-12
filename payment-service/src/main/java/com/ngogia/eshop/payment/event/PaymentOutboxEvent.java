package com.ngogia.eshop.payment.event;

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
@Table(name = "payment_outbox")
public class PaymentOutboxEvent {
    private static final int MAX_ATTEMPTS = 10;

    @Id private UUID id;
    @Column(name = "aggregate_id", nullable = false, updatable = false) private UUID aggregateId;
    @Column(name = "event_type", nullable = false, updatable = false) private String eventType;
    @Column(name = "event_version", nullable = false, updatable = false) private int eventVersion;
    @Column(nullable = false, updatable = false) private String topic;
    @Column(name = "correlation_id", nullable = false, updatable = false) private UUID correlationId;
    @Column(nullable = false, updatable = false, columnDefinition = "TEXT") private String payload;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private OutboxStatus status;
    @Column(name = "occurred_at", nullable = false, updatable = false) private Instant occurredAt;
    @Column(name = "available_at", nullable = false) private Instant availableAt;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "published_at") private Instant publishedAt;
    @Column(nullable = false) private int attempts;
    @Column(name = "last_error", length = 1000) private String lastError;

    protected PaymentOutboxEvent() {
    }

    public PaymentOutboxEvent(PaymentIntegrationEventV1 event, String topic, String payload) {
        id = event.eventId();
        aggregateId = event.aggregateId();
        eventType = event.eventType();
        eventVersion = event.eventVersion();
        this.topic = topic;
        correlationId = event.correlationId();
        this.payload = payload;
        status = OutboxStatus.PENDING;
        occurredAt = event.occurredAt();
        availableAt = event.occurredAt();
        createdAt = event.occurredAt();
    }

    public void markPublished(Instant now) {
        status = OutboxStatus.PUBLISHED;
        publishedAt = now;
        lastError = null;
    }

    public void markFailed(Instant now, String message) {
        attempts++;
        lastError = message == null || message.isBlank() ? "Unknown Kafka publish failure"
                : message.substring(0, Math.min(message.length(), 1000));
        if (attempts >= MAX_ATTEMPTS) status = OutboxStatus.DEAD;
        else availableAt = now.plus(Math.min(300, 1L << Math.min(attempts, 8)), ChronoUnit.SECONDS);
    }

    public UUID getAggregateId() { return aggregateId; }
    public String getTopic() { return topic; }
    public String getPayload() { return payload; }
    public OutboxStatus getStatus() { return status; }
    public Instant getAvailableAt() { return availableAt; }
    public int getAttempts() { return attempts; }
}
