package com.ngogia.eshop.order.notification;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Entity
@Table(name = "order_notification_outbox", uniqueConstraints =
        @UniqueConstraint(name = "uq_order_notification_type", columnNames = {"order_id", "event_type"}))
public class OrderNotificationOutbox {
    @Id
    private UUID id;
    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;
    @Column(name = "event_type", nullable = false, updatable = false)
    private String eventType;
    @Column(nullable = false, updatable = false, columnDefinition = "TEXT")
    private String payload;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationOutboxStatus status;
    @Column(nullable = false)
    private int attempts;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "available_at", nullable = false)
    private Instant availableAt;
    @Column(name = "published_at")
    private Instant publishedAt;
    @Column(name = "last_error")
    private String lastError;

    protected OrderNotificationOutbox() {
    }

    public OrderNotificationOutbox(UUID orderId, String eventType, String payload, Instant now) {
        this.id = UUID.randomUUID();
        this.orderId = orderId;
        this.eventType = eventType;
        this.payload = payload;
        this.status = NotificationOutboxStatus.PENDING;
        this.createdAt = now;
        this.availableAt = now;
    }

    public void markPublished(Instant now) {
        status = NotificationOutboxStatus.PUBLISHED;
        publishedAt = now;
        lastError = null;
    }

    public void markFailed(Instant now, String error) {
        attempts++;
        lastError = truncate(error);
        if (attempts >= 10) status = NotificationOutboxStatus.DEAD;
        else availableAt = now.plus(Math.min(300, 1L << Math.min(attempts, 8)), ChronoUnit.SECONDS);
    }

    private String truncate(String error) {
        String value = error == null || error.isBlank() ? "Unknown Kafka publish failure" : error.strip();
        return value.length() <= 1000 ? value : value.substring(0, 1000);
    }

    public UUID getId() { return id; }
    public UUID getOrderId() { return orderId; }
    public String getEventType() { return eventType; }
    public String getPayload() { return payload; }
    public NotificationOutboxStatus getStatus() { return status; }
    public int getAttempts() { return attempts; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getAvailableAt() { return availableAt; }
    public Instant getPublishedAt() { return publishedAt; }
    public String getLastError() { return lastError; }
}
