package com.ngogia.eshop.order.query.queries;

import com.ngogia.eshop.order.shared.model.OrderStatus;
import java.util.List;

public record ListCustomerOrdersQuery(String customerId, List<OrderStatus> statuses, int page, int size) {}
