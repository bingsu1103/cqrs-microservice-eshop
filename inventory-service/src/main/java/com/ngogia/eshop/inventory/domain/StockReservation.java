package com.ngogia.eshop.inventory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "stock_reservations", uniqueConstraints =
        @UniqueConstraint(name = "uk_stock_reservation_order_sku", columnNames = {"order_id", "sku_id"}))
public class StockReservation {

    @Id
    private UUID id;

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Column(name = "sku_id", nullable = false, updatable = false)
    private UUID skuId;

    @Column(nullable = false, updatable = false)
    private long quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReservationStatus status;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected StockReservation() {
    }

    public StockReservation(UUID id, UUID orderId, UUID skuId, long quantity, Instant expiresAt, Instant now) {
        if (id == null || orderId == null || skuId == null || expiresAt == null || now == null) {
            throw new IllegalArgumentException("Reservation identifiers and timestamps are required");
        }
        if (quantity <= 0) throw new InventoryRuleViolation("Quantity must be greater than zero");
        this.id = id;
        this.orderId = orderId;
        this.skuId = skuId;
        this.quantity = quantity;
        this.status = ReservationStatus.ACTIVE;
        this.expiresAt = expiresAt;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void release(Instant now) {
        if (status == ReservationStatus.CONFIRMED) {
            throw new InventoryRuleViolation("Confirmed reservation cannot be released");
        }
        if (status == ReservationStatus.ACTIVE) {
            status = ReservationStatus.RELEASED;
            updatedAt = now;
        }
    }

    public void confirm(Instant now) {
        if (status == ReservationStatus.RELEASED) {
            throw new InventoryRuleViolation("Released reservation cannot be confirmed");
        }
        if (status == ReservationStatus.ACTIVE) {
            status = ReservationStatus.CONFIRMED;
            updatedAt = now;
        }
    }

    public boolean matches(long requestedQuantity) { return quantity == requestedQuantity; }
    public UUID getId() { return id; }
    public UUID getOrderId() { return orderId; }
    public UUID getSkuId() { return skuId; }
    public long getQuantity() { return quantity; }
    public ReservationStatus getStatus() { return status; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
