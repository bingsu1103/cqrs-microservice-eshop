package com.ngogia.eshop.order.saga;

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
@Table(name = "order_workflow_outbox", uniqueConstraints =
        @UniqueConstraint(name = "uq_order_workflow_action", columnNames = {"order_id", "action"}))
public class OrderWorkflowOutbox {
    private static final int MAX_ATTEMPTS = 10;

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;
    @Column(name = "order_id", nullable = false)
    private UUID orderId;
    @Enumerated(EnumType.STRING)
    @Column(name = "action", length = 40, nullable = false)
    private WorkflowAction action;
    @Column(name = "payload", columnDefinition = "TEXT", nullable = false)
    private String payload;
    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20, nullable = false)
    private WorkflowOutboxStatus status;
    @Column(name = "attempts", nullable = false)
    private int attempts;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "available_at", nullable = false)
    private Instant availableAt;
    @Column(name = "published_at")
    private Instant publishedAt;
    @Column(name = "last_error", length = 1000)
    private String lastError;

    protected OrderWorkflowOutbox() {}

    public OrderWorkflowOutbox(UUID orderId, WorkflowAction action, String payload, Instant now) {
        this.id = UUID.randomUUID();
        this.orderId = orderId;
        this.action = action;
        this.payload = payload;
        this.status = WorkflowOutboxStatus.PENDING;
        this.attempts = 0;
        this.createdAt = now;
        this.availableAt = now;
    }

    public void markPublished(Instant now) {
        status = WorkflowOutboxStatus.PUBLISHED;
        publishedAt = now;
        lastError = null;
    }

    public void markFailed(Instant now, String message) {
        attempts++;
        lastError = truncate(message);
        if (attempts >= MAX_ATTEMPTS) {
            status = WorkflowOutboxStatus.DEAD;
        } else {
            availableAt = now.plus(Math.min(300, 1L << Math.min(attempts, 8)), ChronoUnit.SECONDS);
        }
    }

    private String truncate(String message) {
        if (message == null || message.isBlank()) return "Unknown Kafka publish failure";
        return message.length() <= 1000 ? message : message.substring(0, 1000);
    }

    public UUID getId() { return id; }
    public UUID getOrderId() { return orderId; }
    public WorkflowAction getAction() { return action; }
    public String getPayload() { return payload; }
    public WorkflowOutboxStatus getStatus() { return status; }
    public int getAttempts() { return attempts; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getAvailableAt() { return availableAt; }
    public Instant getPublishedAt() { return publishedAt; }
    public String getLastError() { return lastError; }
}
