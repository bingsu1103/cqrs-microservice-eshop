package com.ngogia.eshop.gateway.resilience;

import com.ngogia.eshop.gateway.filter.CorrelationIdWebFilter;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import static org.assertj.core.api.Assertions.assertThat;

class DownstreamFallbackControllerTest {

    @Test
    void returnsServiceUnavailableProblemWithCorrelationId() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/catalog/products"));
        exchange.getAttributes().put(CorrelationIdWebFilter.EXCHANGE_ATTRIBUTE,
                "00000000-0000-0000-0000-000000000001");

        var response = new DownstreamFallbackController().unavailable(exchange).block();

        assertThat(response).isNotNull();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getTitle()).isEqualTo("Downstream service unavailable");
        assertThat(response.getBody().getStatus()).isEqualTo(503);
        assertThat(response.getBody().getInstance().toString()).isEqualTo("/api/v1/catalog/products");
        assertThat(response.getBody().getProperties())
                .containsEntry("correlationId", "00000000-0000-0000-0000-000000000001");
    }
}
