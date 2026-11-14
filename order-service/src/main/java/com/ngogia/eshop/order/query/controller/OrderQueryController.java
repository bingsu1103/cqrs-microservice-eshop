package com.ngogia.eshop.order.query.controller;

import com.ngogia.eshop.order.command.controller.OrderNotFound;
import com.ngogia.eshop.order.query.model.OrderPageResponse;
import com.ngogia.eshop.order.query.model.OrderResponse;
import com.ngogia.eshop.order.query.queries.GetOrderQuery;
import com.ngogia.eshop.order.query.queries.ListCustomerOrdersQuery;
import com.ngogia.eshop.order.shared.model.OrderStatus;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderQueryController {
    private final QueryGateway queryGateway;

    public OrderQueryController(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @GetMapping
    public OrderPageResponse list(@AuthenticationPrincipal Jwt jwt,
                                  @RequestParam(required = false) List<OrderStatus> status,
                                  @RequestParam(defaultValue = "0") int page,
                                  @RequestParam(defaultValue = "20") int size) {
        if (page < 0 || size < 1 || size > 100) throw new IllegalArgumentException("Invalid page or size");
        return queryGateway.query(new ListCustomerOrdersQuery(jwt.getSubject(), status, page, size),
                ResponseTypes.instanceOf(OrderPageResponse.class)).join();
    }

    @GetMapping("/{orderId}")
    public OrderResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID orderId) {
        return queryGateway.query(new GetOrderQuery(orderId, jwt.getSubject(), false),
                        ResponseTypes.optionalInstanceOf(OrderResponse.class)).join()
                .orElseThrow(() -> new OrderNotFound(orderId));
    }
}
