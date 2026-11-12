package com.ngogia.eshop.payment.gateway;

public record PaymentSession(String providerTransactionReference, String paymentUrl) {
}
