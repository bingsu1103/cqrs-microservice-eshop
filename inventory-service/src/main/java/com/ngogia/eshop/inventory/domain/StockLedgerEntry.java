package com.ngogia.eshop.inventory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "stock_ledger")
public class StockLedgerEntry {

    @Id
    private UUID id;
    @Column(name = "sku_id", nullable = false, updatable = false)
    private UUID skuId;
    @Column(name = "reservation_id", updatable = false)
    private UUID reservationId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private LedgerOperation operation;
    @Column(name = "delta_on_hand", nullable = false, updatable = false)
    private long deltaOnHand;
    @Column(name = "delta_reserved", nullable = false, updatable = false)
    private long deltaReserved;
    @Column(name = "on_hand_after", nullable = false, updatable = false)
    private long onHandAfter;
    @Column(name = "reserved_after", nullable = false, updatable = false)
    private long reservedAfter;
    @Column(nullable = false, length = 500, updatable = false)
    private String reason;
    @Column(name = "idempotency_key", length = 128, unique = true, updatable = false)
    private String idempotencyKey;
    @Column(name = "actor_id", nullable = false, updatable = false)
    private String actorId;
    @Column(name = "correlation_id", nullable = false, updatable = false)
    private UUID correlationId;
    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    protected StockLedgerEntry() {
    }

    public StockLedgerEntry(UUID id, UUID skuId, UUID reservationId, LedgerOperation operation,
                            long deltaOnHand, long deltaReserved, long onHandAfter, long reservedAfter,
                            String reason, String idempotencyKey, String actorId,
                            UUID correlationId, Instant occurredAt) {
        this.id = id;
        this.skuId = skuId;
        this.reservationId = reservationId;
        this.operation = operation;
        this.deltaOnHand = deltaOnHand;
        this.deltaReserved = deltaReserved;
        this.onHandAfter = onHandAfter;
        this.reservedAfter = reservedAfter;
        this.reason = reason;
        this.idempotencyKey = idempotencyKey;
        this.actorId = actorId;
        this.correlationId = correlationId;
        this.occurredAt = occurredAt;
    }

    public UUID getId() { return id; }
    public UUID getSkuId() { return skuId; }
    public UUID getReservationId() { return reservationId; }
    public LedgerOperation getOperation() { return operation; }
    public long getDeltaOnHand() { return deltaOnHand; }
    public long getDeltaReserved() { return deltaReserved; }
    public long getOnHandAfter() { return onHandAfter; }
    public long getReservedAfter() { return reservedAfter; }
    public String getReason() { return reason; }
    public String getActorId() { return actorId; }
    public UUID getCorrelationId() { return correlationId; }
    public Instant getOccurredAt() { return occurredAt; }
}
