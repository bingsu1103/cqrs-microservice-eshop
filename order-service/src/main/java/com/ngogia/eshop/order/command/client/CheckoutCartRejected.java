package com.ngogia.eshop.order.command.client;

public final class CheckoutCartRejected extends RuntimeException {
    public CheckoutCartRejected(String message) { super(message); }
}
