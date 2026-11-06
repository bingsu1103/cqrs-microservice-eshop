package com.ngogia.eshop.order.saga;

public enum WorkflowAction {
    RESERVE_STOCK,
    CREATE_PAYMENT,
    CONFIRM_STOCK,
    RELEASE_STOCK,
    CANCEL_PAYMENT
}
