package com.ngogia.eshop.order.command.client;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public record CartValidationSnapshot(boolean valid, CartSnapshot cart, List<Issue> issues) {
    public record CartSnapshot(List<Item> items, String currency) {}
    public record Item(UUID productId, UUID skuId, String productName, String skuCode,
                       Map<String, String> optionValues, long unitPrice, String currency, int quantity) {}
    public record Issue(UUID productId, UUID skuId, String code, String detail) {}
}
