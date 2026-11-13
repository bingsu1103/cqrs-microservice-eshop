package com.ngogia.eshop.payment.service;

import java.util.UUID;

public class PaymentNotFound extends RuntimeException {
    public PaymentNotFound(UUID paymentId) {
        super("Payment not found: " + paymentId);
    }

    public PaymentNotFound(String providerReference) {
        super("Payment not found: " + providerReference);
    }
}
