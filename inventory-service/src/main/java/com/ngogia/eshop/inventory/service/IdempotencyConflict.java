package com.ngogia.eshop.inventory.service;

public final class IdempotencyConflict extends RuntimeException {
    public IdempotencyConflict(String message) {
        super(message);
    }
}
