package com.ngogia.eshop.cart.domain;

public class CartRuleViolation extends RuntimeException {
    public CartRuleViolation(String message) {
        super(message);
    }
}
