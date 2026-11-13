package com.ngogia.eshop.payment.service;

public record BraintreeCheckoutResult(String status, String providerPaymentId) {
}
