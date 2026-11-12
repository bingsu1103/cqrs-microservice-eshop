package com.ngogia.eshop.order.shared.model;

public enum OrderStatus {
    PENDING,
    STOCK_RESERVED,
    PAYMENT_PENDING,
    PAID,
    CONFIRMED,
    CANCELLING,
    CANCELLED,
    PAYMENT_FAILED,
    REFUNDED,
    PAYMENT_RECOVERY_REQUIRED
}
