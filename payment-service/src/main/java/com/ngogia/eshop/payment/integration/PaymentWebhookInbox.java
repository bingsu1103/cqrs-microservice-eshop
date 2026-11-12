package com.ngogia.eshop.payment.integration;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "payment_webhook_inbox")
public class PaymentWebhookInbox {
    @Id
    @Column(name = "payload_hash")
    private String payloadHash;
    @Column(nullable = false, updatable = false)
    private String provider;
    @Column(name = "provider_txn_ref", nullable = false, updatable = false)
    private String providerTxnRef;
    @Column(name = "processed_at", nullable = false, updatable = false)
    private Instant processedAt;

    protected PaymentWebhookInbox() {
    }

    public PaymentWebhookInbox(String payloadHash, String providerTxnRef, Instant processedAt) {
        this.payloadHash = payloadHash;
        this.provider = "VNPAY";
        this.providerTxnRef = providerTxnRef;
        this.processedAt = processedAt;
    }
}
