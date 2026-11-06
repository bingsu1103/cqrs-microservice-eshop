package com.ngogia.eshop.order.command.data;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "order_idempotency_key")
@IdClass(OrderIdempotencyKey.Key.class)
public class OrderIdempotencyKey {
    @Id
    @Column(name = "customer_id", length = 255, nullable = false)
    private String customerId;

    @Id
    @Column(name = "idempotency_key", length = 128, nullable = false)
    private String idempotencyKey;

    @Column(name = "order_id", nullable = false, unique = true)
    private UUID orderId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected OrderIdempotencyKey() {}

    public OrderIdempotencyKey(String customerId, String idempotencyKey, UUID orderId, Instant createdAt) {
        this.customerId = customerId;
        this.idempotencyKey = idempotencyKey;
        this.orderId = orderId;
        this.createdAt = createdAt;
    }

    public UUID orderId() { return orderId; }

    public record Key(String customerId, String idempotencyKey) implements Serializable {}
}
