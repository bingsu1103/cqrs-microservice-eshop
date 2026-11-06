package com.ngogia.eshop.order.query.queries;

import java.util.UUID;

public record GetOrderQuery(UUID orderId, String customerId, boolean admin) {}
