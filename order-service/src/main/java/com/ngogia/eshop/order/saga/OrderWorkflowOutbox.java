package com.ngogia.eshop.order.saga;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "order_workflow_outbox", uniqueConstraints =
        @UniqueConstraint(name = "uq_order_workflow_action", columnNames = {"order_id", "action"}))
public class OrderWorkflowOutbox {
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
    @Column(name = "status", length = 20, nullable = false)
    private String status;
    @Column(name = "attempts", nullable = false)
    private int attempts;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "available_at", nullable = false)
    private Instant availableAt;

    protected OrderWorkflowOutbox() {}

    public OrderWorkflowOutbox(UUID orderId, WorkflowAction action, String payload, Instant now) {
        this.id = UUID.randomUUID();
        this.orderId = orderId;
        this.action = action;
        this.payload = payload;
        this.status = "PENDING";
        this.attempts = 0;
        this.createdAt = now;
        this.availableAt = now;
    }
}
