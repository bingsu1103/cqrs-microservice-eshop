package com.ngogia.eshop.payment.gateway;

public record BraintreeRefundResult(boolean successful, String refundTransactionId, String message) {
}
