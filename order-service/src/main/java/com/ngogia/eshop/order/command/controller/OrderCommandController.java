package com.ngogia.eshop.order.command.controller;

import com.ngogia.eshop.order.command.command.StartOrderCancellationCommand;
import com.ngogia.eshop.order.command.model.CreateOrderRequest;
import com.ngogia.eshop.order.command.model.OrderCommandResponse;
import com.ngogia.eshop.order.command.service.CheckoutService;
import com.ngogia.eshop.order.query.model.OrderResponse;
import com.ngogia.eshop.order.query.queries.GetOrderQuery;
import jakarta.validation.Valid;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.Clock;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderCommandController {
    private final CheckoutService checkoutService;
    private final CommandGateway commandGateway;
    private final QueryGateway queryGateway;
    private final Clock clock;

    public OrderCommandController(CheckoutService checkoutService, CommandGateway commandGateway,
                                  QueryGateway queryGateway, Clock clock) {
        this.checkoutService = checkoutService;
        this.commandGateway = commandGateway;
        this.queryGateway = queryGateway;
        this.clock = clock;
    }

    @PostMapping
    public ResponseEntity<OrderCommandResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String bearerToken,
            @RequestHeader(value = "X-Correlation-ID", required = false) String correlationId,
            @Valid @RequestBody CreateOrderRequest request) {
        OrderCommandResponse response = checkoutService.checkout(jwt.getSubject(), jwt.getClaimAsString("email"),
                idempotencyKey,
                request.toAddress(), bearerToken, correlationId);
        URI location = URI.create("/api/v1/orders/" + response.orderId());
        return response.idempotentReplay()
                ? ResponseEntity.ok().location(location).body(response)
                : ResponseEntity.created(location).body(response);
    }

    @PostMapping("/{orderId}/cancel")
    public OrderCommandResponse cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID orderId) {
        queryGateway.query(new GetOrderQuery(orderId, jwt.getSubject(), false),
                        ResponseTypes.optionalInstanceOf(OrderResponse.class)).join()
                .orElseThrow(() -> new OrderNotFound(orderId));
        commandGateway.sendAndWait(new StartOrderCancellationCommand(orderId, "Cancelled by customer", clock.instant()));
        return new OrderCommandResponse(orderId, false);
    }
}
