package com.ngogia.eshop.inventory.integration;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inventory_command_inbox")
public class InventoryCommandInbox {
    @Id
    @Column(name = "command_id")
    private UUID commandId;
    @Column(name = "command_type", nullable = false, updatable = false)
    private String commandType;
    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;
    @Column(name = "processed_at", nullable = false, updatable = false)
    private Instant processedAt;

    protected InventoryCommandInbox() {
    }

    public InventoryCommandInbox(UUID commandId, String commandType, UUID orderId, Instant processedAt) {
        this.commandId = commandId;
        this.commandType = commandType;
        this.orderId = orderId;
        this.processedAt = processedAt;
    }
}
