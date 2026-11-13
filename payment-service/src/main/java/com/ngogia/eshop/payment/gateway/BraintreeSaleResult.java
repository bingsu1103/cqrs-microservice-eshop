package com.ngogia.eshop.payment.gateway;

public record BraintreeSaleResult(boolean successful, String transactionId, String message) {
}
