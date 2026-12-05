package com.ngogia.eshop.order.command.client;

public final class CartServiceUnavailable extends RuntimeException {
    CartServiceUnavailable(Throwable cause) {
        super("Cart validation service is unavailable", cause);
    }
}
