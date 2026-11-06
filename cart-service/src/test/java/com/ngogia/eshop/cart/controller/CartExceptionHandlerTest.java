package com.ngogia.eshop.cart.controller;

import com.ngogia.eshop.cart.client.DownstreamServiceUnavailable;
import com.ngogia.eshop.cart.client.ProductUnavailable;
import com.ngogia.eshop.cart.domain.CartRuleViolation;
import com.ngogia.eshop.cart.repository.CartConcurrentModification;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CartExceptionHandlerTest {
    private final CartExceptionHandler handler = new CartExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/cart/items");

    @Test
    void mapsBusinessConflictAndCorrelationId() {
        request.addHeader("X-Correlation-ID", "00000000-0000-0000-0000-000000000201");
        var detail = handler.conflict(new ProductUnavailable(UUID.randomUUID()), request);
        assertThat(detail.getStatus()).isEqualTo(409);
        assertThat(detail.getProperties()).containsKey("correlationId");

        assertThat(handler.conflict(new CartRuleViolation("invalid"), request).getStatus()).isEqualTo(409);
    }

    @Test
    void mapsRetryableDependencyAndBadRequestErrors() {
        var concurrent = handler.concurrent(new CartConcurrentModification(), request);
        assertThat(concurrent.getStatus()).isEqualTo(409);
        assertThat(concurrent.getProperties()).containsEntry("retryable", true);
        assertThat(handler.unavailable(new DownstreamServiceUnavailable("Catalog", null), request).getStatus())
                .isEqualTo(503);
        assertThat(handler.badRequest(new IllegalArgumentException("bad"), request).getStatus()).isEqualTo(400);
        assertThat(handler.badRequest(new ArithmeticException("overflow"), request).getStatus()).isEqualTo(400);
    }
}
