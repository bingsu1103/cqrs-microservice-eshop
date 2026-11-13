package com.ngogia.eshop.payment.service;

public class BraintreeCheckoutConflict extends RuntimeException {
    public BraintreeCheckoutConflict(String message) {
        super(message);
    }
}
