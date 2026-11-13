package com.ngogia.eshop.payment.gateway;

public record PaymentSession(String provider, String providerTransactionReference, String paymentUrl) {
    public PaymentSession(String providerTransactionReference, String paymentUrl) {
        this("VNPAY", providerTransactionReference, paymentUrl);
    }
}
