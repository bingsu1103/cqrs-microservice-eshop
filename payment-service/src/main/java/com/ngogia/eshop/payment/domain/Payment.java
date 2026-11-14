package com.ngogia.eshop.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "payments")
public class Payment {
    @Id
    private UUID id;
    @Column(name = "order_id", nullable = false, updatable = false, unique = true)
    private UUID orderId;
    @Column(nullable = false, updatable = false)
    private String provider;
    @Column(name = "provider_txn_ref", nullable = false, updatable = false, unique = true)
    private String providerTxnRef;
    @Column(name = "provider_payment_id")
    private String providerPaymentId;
    @Column(nullable = false, updatable = false)
    private long amount;
    @Column(nullable = false, updatable = false, length = 3)
    private String currency;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus status;
    @Column(name = "payment_url", nullable = false, updatable = false, columnDefinition = "TEXT")
    private String paymentUrl;
    @Column(name = "failure_code")
    private String failureCode;
    @Column(name = "idempotency_key", nullable = false, updatable = false, unique = true)
    private UUID idempotencyKey;
    @Version
    private long version;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Payment() {
    }

    public Payment(UUID id, UUID orderId, long amount, String currency, UUID idempotencyKey,
                   String providerTxnRef, String paymentUrl, Instant now) {
        this(id, orderId, amount, currency, idempotencyKey, "VNPAY", providerTxnRef, paymentUrl, now);
    }

    public Payment(UUID id, UUID orderId, long amount, String currency, UUID idempotencyKey, String provider,
                   String providerTxnRef, String paymentUrl, Instant now) {
        this.id = Objects.requireNonNull(id, "Payment id is required");
        this.orderId = Objects.requireNonNull(orderId, "Order id is required");
        if (amount <= 0) throw new IllegalArgumentException("Payment amount must be positive");
        this.amount = amount;
        this.currency = required(currency, "Currency").toUpperCase(Locale.ROOT);
        if (!"VND".equals(this.currency)) throw new IllegalArgumentException("Payments currently support VND only");
        this.idempotencyKey = Objects.requireNonNull(idempotencyKey, "Idempotency key is required");
        this.provider = required(provider, "Payment provider").toUpperCase(Locale.ROOT);
        this.providerTxnRef = required(providerTxnRef, "Provider transaction reference");
        this.paymentUrl = required(paymentUrl, "Payment URL");
        this.status = PaymentStatus.PENDING;
        this.createdAt = Objects.requireNonNull(now, "Creation time is required");
        this.updatedAt = now;
    }

    public void succeed(String providerPaymentId, Instant now) {
        if (status == PaymentStatus.SUCCEEDED && Objects.equals(this.providerPaymentId, providerPaymentId)) return;
        if (status != PaymentStatus.PENDING) throw new IllegalStateException("Only a pending payment can succeed");
        this.providerPaymentId = required(providerPaymentId, "Provider payment id");
        this.status = PaymentStatus.SUCCEEDED;
        this.updatedAt = Objects.requireNonNull(now);
    }

    public void succeedAfterCancellation(String providerPaymentId, Instant now) {
        if (status != PaymentStatus.CANCELLED) {
            throw new IllegalStateException("Only a cancelled payment can record late success");
        }
        this.providerPaymentId = required(providerPaymentId, "Provider payment id");
        this.status = PaymentStatus.SUCCEEDED;
        this.updatedAt = Objects.requireNonNull(now);
    }

    public void fail(String code, Instant now) {
        if (status == PaymentStatus.FAILED) return;
        if (status != PaymentStatus.PENDING) throw new IllegalStateException("Only a pending payment can fail");
        this.failureCode = required(code, "Failure code");
        this.status = PaymentStatus.FAILED;
        this.updatedAt = Objects.requireNonNull(now);
    }

    public void cancel(Instant now) {
        if (status == PaymentStatus.CANCELLED) return;
        if (status != PaymentStatus.PENDING) throw new IllegalStateException("Only a pending payment can be cancelled");
        this.status = PaymentStatus.CANCELLED;
        this.updatedAt = Objects.requireNonNull(now);
    }

    public void beginRefund(Instant now) {
        if (status == PaymentStatus.REFUND_PENDING) return;
        if (status != PaymentStatus.SUCCEEDED) {
            throw new IllegalStateException("Only a succeeded payment can be refunded");
        }
        status = PaymentStatus.REFUND_PENDING;
        updatedAt = Objects.requireNonNull(now);
    }

    public void completeRefund(boolean fullyRefunded, Instant now) {
        if (status != PaymentStatus.REFUND_PENDING) {
            throw new IllegalStateException("Payment has no pending refund");
        }
        status = fullyRefunded ? PaymentStatus.REFUNDED : PaymentStatus.SUCCEEDED;
        updatedAt = Objects.requireNonNull(now);
    }

    public void failRefund(Instant now) {
        if (status != PaymentStatus.REFUND_PENDING) {
            throw new IllegalStateException("Payment has no pending refund");
        }
        status = PaymentStatus.SUCCEEDED;
        updatedAt = Objects.requireNonNull(now);
    }

    private static String required(String value, String field) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(field + " is required");
        return value;
    }

    public UUID getId() { return id; }
    public UUID getOrderId() { return orderId; }
    public String getProvider() { return provider; }
    public long getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public PaymentStatus getStatus() { return status; }
    public String getProviderTxnRef() { return providerTxnRef; }
    public String getProviderPaymentId() { return providerPaymentId; }
    public String getPaymentUrl() { return paymentUrl; }
    public String getFailureCode() { return failureCode; }
    public UUID getIdempotencyKey() { return idempotencyKey; }
    public long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
