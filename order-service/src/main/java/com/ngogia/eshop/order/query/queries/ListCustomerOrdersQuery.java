package com.ngogia.eshop.order.query.queries;

public record ListCustomerOrdersQuery(String customerId, int page, int size) {}
