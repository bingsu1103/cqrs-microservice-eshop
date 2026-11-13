package com.ngogia.eshop.payment.gateway;

public record BraintreeTransactionResult(State state, String transactionId, String detail) {
    public enum State {
        SUCCEEDED,
        FAILED,
        PENDING,
        NOT_FOUND
    }
}
