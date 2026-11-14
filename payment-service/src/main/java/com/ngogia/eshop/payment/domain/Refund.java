package com.ngogia.eshop.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "refunds")
public class Refund {
    @Id private UUID id;
    @Column(name = "payment_id", nullable = false, updatable = false) private UUID paymentId;
    @Column(nullable = false, updatable = false) private long amount;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private RefundStatus status;
    @Column(name = "idempotency_key", nullable = false, updatable = false, unique = true)
    private String idempotencyKey;
    @Column(name = "provider_request_id", nullable = false, updatable = false, unique = true)
    private String providerRequestId;
    @Column(name = "provider_refund_id") private String providerRefundId;
    @Column(name = "transaction_type", nullable = false, updatable = false, length = 2)
    private String transactionType;
    @Column(name = "response_code") private String responseCode;
    @Column(nullable = false, updatable = false) private String reason;
    @Column(name = "created_by", nullable = false, updatable = false) private String createdBy;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version private long version;

    protected Refund() {
    }

    public Refund(UUID id, UUID paymentId, long amount, String idempotencyKey, String transactionType,
                  String reason, String createdBy, Instant now) {
        this.id = Objects.requireNonNull(id);
        this.paymentId = Objects.requireNonNull(paymentId);
        if (amount <= 0) throw new IllegalArgumentException("Refund amount must be positive");
        this.amount = amount;
        this.idempotencyKey = required(idempotencyKey, "Idempotency key");
        this.providerRequestId = id.toString().replace("-", "");
        this.transactionType = required(transactionType, "Transaction type");
        if (!"02".equals(transactionType) && !"03".equals(transactionType)) {
            throw new IllegalArgumentException("Unsupported refund transaction type");
        }
        this.reason = required(reason, "Refund reason");
        this.createdBy = required(createdBy, "Refund actor");
        this.status = RefundStatus.PENDING;
        this.createdAt = Objects.requireNonNull(now);
        this.updatedAt = now;
    }

    public void succeed(String providerRefundId, String responseCode, Instant now) {
        if (status == RefundStatus.SUCCEEDED) return;
        if (status != RefundStatus.PENDING) throw new IllegalStateException("Only a pending refund can succeed");
        this.providerRefundId = required(providerRefundId, "Provider refund id");
        this.responseCode = required(responseCode, "Response code");
        this.status = RefundStatus.SUCCEEDED;
        this.updatedAt = Objects.requireNonNull(now);
    }

    public void fail(String responseCode, Instant now) {
        if (status == RefundStatus.FAILED) return;
        if (status != RefundStatus.PENDING) throw new IllegalStateException("Only a pending refund can fail");
        this.responseCode = required(responseCode, "Response code");
        this.status = RefundStatus.FAILED;
        this.updatedAt = Objects.requireNonNull(now);
    }

    private static String required(String value, String name) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(name + " is required");
        return value;
    }

    public UUID getId() { return id; }
    public UUID getPaymentId() { return paymentId; }
    public long getAmount() { return amount; }
    public RefundStatus getStatus() { return status; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getProviderRequestId() { return providerRequestId; }
    public String getProviderRefundId() { return providerRefundId; }
    public String getTransactionType() { return transactionType; }
    public String getResponseCode() { return responseCode; }
    public String getReason() { return reason; }
    public String getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
