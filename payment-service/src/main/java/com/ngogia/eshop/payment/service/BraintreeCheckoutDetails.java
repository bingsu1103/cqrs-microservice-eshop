package com.ngogia.eshop.payment.service;

public record BraintreeCheckoutDetails(String clientToken, long amount, String currency,
                                       String providerTransactionReference) {
}
