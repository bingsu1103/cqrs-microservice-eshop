package com.ngogia.eshop.inventory.domain;

public class InventoryRuleViolation extends RuntimeException {
    public InventoryRuleViolation(String message) {
        super(message);
    }
}
