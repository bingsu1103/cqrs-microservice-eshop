package com.ngogia.eshop.inventory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inventory_items")
public class InventoryItem {

    @Id
    @Column(name = "sku_id", nullable = false, updatable = false)
    private UUID skuId;

    @Column(name = "on_hand", nullable = false)
    private long onHand;

    @Column(name = "reserved", nullable = false)
    private long reserved;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected InventoryItem() {
    }

    private InventoryItem(UUID skuId, Instant now) {
        this.skuId = skuId;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public static InventoryItem empty(UUID skuId, Instant now) {
        if (skuId == null || now == null) throw new IllegalArgumentException("skuId and now are required");
        return new InventoryItem(skuId, now);
    }

    public void adjust(long delta, Instant now) {
        if (delta == 0) throw new InventoryRuleViolation("Adjustment delta must not be zero");
        long next = Math.addExact(onHand, delta);
        if (next < reserved) throw new InventoryRuleViolation("Adjustment would make on-hand lower than reserved");
        if (next < 0) throw new InventoryRuleViolation("On-hand stock cannot be negative");
        onHand = next;
        updatedAt = now;
    }

    public void reserve(long quantity, Instant now) {
        requirePositive(quantity);
        if (available() < quantity) throw new InsufficientStock(skuId, quantity, available());
        reserved = Math.addExact(reserved, quantity);
        updatedAt = now;
    }

    public void release(long quantity, Instant now) {
        requirePositive(quantity);
        if (reserved < quantity) throw new InventoryRuleViolation("Cannot release more stock than reserved");
        reserved -= quantity;
        updatedAt = now;
    }

    public void confirm(long quantity, Instant now) {
        requirePositive(quantity);
        if (reserved < quantity || onHand < quantity) {
            throw new InventoryRuleViolation("Cannot confirm unavailable reserved stock");
        }
        reserved -= quantity;
        onHand -= quantity;
        updatedAt = now;
    }

    private void requirePositive(long quantity) {
        if (quantity <= 0) throw new InventoryRuleViolation("Quantity must be greater than zero");
    }

    public long available() {
        return onHand - reserved;
    }

    public UUID getSkuId() { return skuId; }
    public long getOnHand() { return onHand; }
    public long getReserved() { return reserved; }
    public long getVersion() { return version; }
    public Instant getUpdatedAt() { return updatedAt; }
}
