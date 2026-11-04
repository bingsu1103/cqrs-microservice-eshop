package com.ngogia.eshop.gateway.security;

import tools.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityProblemWriterTest {

    @Test
    void writesProblemDetailsWithCorrelationId() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/orders")
                .header("X-Correlation-ID", "00000000-0000-0000-0000-000000000001"));

        new SecurityProblemWriter(new ObjectMapper())
                .write(exchange, HttpStatus.UNAUTHORIZED, "Authentication required").block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(exchange.getResponse().getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(exchange.getResponse().getBodyAsString().block())
                .contains("00000000-0000-0000-0000-000000000001")
                .contains("/api/v1/orders");
    }

    @Test
    void omitsCorrelationIdWhenFilterHasNotProvidedOne() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/missing"));
        new SecurityProblemWriter(new ObjectMapper())
                .write(exchange, HttpStatus.FORBIDDEN, "Insufficient permission").block();
        assertThat(exchange.getResponse().getBodyAsString().block())
                .contains("\"status\":403")
                .doesNotContain("correlationId");
    }

    @Test
    void doesNotRewriteCommittedResponses() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/committed"));
        exchange.getResponse().setComplete().block();
        new SecurityProblemWriter(new ObjectMapper())
                .write(exchange, HttpStatus.UNAUTHORIZED, "Authentication required").block();
        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }
}
