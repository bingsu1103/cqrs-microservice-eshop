package com.ngogia.eshop.order.command.controller;

import java.util.UUID;

public final class OrderNotFound extends RuntimeException {
    public OrderNotFound(UUID orderId) { super("Order not found: " + orderId); }
}
