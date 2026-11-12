package com.ngogia.eshop.payment.service;

public class RefundConflict extends RuntimeException {
    public RefundConflict(String message) {
        super(message);
    }
}
