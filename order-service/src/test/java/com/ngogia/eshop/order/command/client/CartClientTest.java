package com.ngogia.eshop.order.command.client;

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CartClientTest {
    @Test
    void forwardsBearerAndCorrelationAndReadsValidation() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://cart/api/v1/cart/validate"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer token"))
                .andExpect(header("X-Correlation-ID", "correlation"))
                .andRespond(withSuccess("""
                        {"valid":true,"cart":{"items":[],"currency":"VND"},"issues":[]}
                        """, MediaType.APPLICATION_JSON));

        var result = client(builder).validate("Bearer token", "correlation");
        assertThat(result.valid()).isTrue();
        server.verify();
    }

    @Test
    void mapsEmptyAndServerFailureToCheckoutRejection() {
        RestClient.Builder emptyBuilder = RestClient.builder();
        MockRestServiceServer emptyServer = MockRestServiceServer.bindTo(emptyBuilder).build();
        emptyServer.expect(requestTo("http://cart/api/v1/cart/validate")).andRespond(withNoContent());
        assertThatThrownBy(() -> client(emptyBuilder).validate("Bearer token", null))
                .isInstanceOf(CheckoutCartRejected.class).hasMessageContaining("no body");

        RestClient.Builder errorBuilder = RestClient.builder();
        MockRestServiceServer errorServer = MockRestServiceServer.bindTo(errorBuilder).build();
        errorServer.expect(requestTo("http://cart/api/v1/cart/validate")).andRespond(withServerError());
        errorServer.expect(requestTo("http://cart/api/v1/cart/validate")).andRespond(withServerError());
        assertThatThrownBy(() -> client(errorBuilder).validate("Bearer token", " "))
                .isInstanceOf(CheckoutCartRejected.class).hasMessageContaining("unavailable");
    }

    @Test
    void retriesTransientServerFailureOnceThenReturnsValidation() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://cart/api/v1/cart/validate")).andRespond(withServerError());
        server.expect(requestTo("http://cart/api/v1/cart/validate"))
                .andRespond(withSuccess("""
                        {"valid":true,"cart":{"items":[],"currency":"VND"},"issues":[]}
                        """, MediaType.APPLICATION_JSON));

        assertThat(client(builder).validate("Bearer token", "correlation").valid()).isTrue();
        server.verify();
    }

    @Test
    void doesNotRetryClientRejection() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(ExpectedCount.once(), requestTo("http://cart/api/v1/cart/validate"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST));

        assertThatThrownBy(() -> client(builder).validate("Bearer token", null))
                .isInstanceOf(CheckoutCartRejected.class);
        server.verify();
    }

    @Test
    void doesNotRetryMalformedSuccessfulResponse() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(ExpectedCount.once(), requestTo("http://cart/api/v1/cart/validate"))
                .andRespond(withSuccess("{not-json", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client(builder).validate("Bearer token", null))
                .isInstanceOf(CheckoutCartRejected.class);
        server.verify();
    }

    @Test
    void openCircuitPreventsAnotherCartTransportCall() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(ExpectedCount.twice(), requestTo("http://cart/api/v1/cart/validate"))
                .andRespond(withServerError());
        CircuitBreakerRegistry circuitBreakers = CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .slidingWindowSize(2)
                .minimumNumberOfCalls(2)
                .failureRateThreshold(50)
                .recordException(error -> error instanceof CartServiceUnavailable)
                .build());
        RetryRegistry retries = RetryRegistry.of(RetryConfig.custom().maxAttempts(1).build());
        CartClient client = new CartClient(builder.baseUrl("http://cart").build(), circuitBreakers, retries);

        assertThatThrownBy(() -> client.validate("Bearer token", null)).isInstanceOf(CheckoutCartRejected.class);
        assertThatThrownBy(() -> client.validate("Bearer token", null)).isInstanceOf(CheckoutCartRejected.class);
        assertThatThrownBy(() -> client.validate("Bearer token", null)).isInstanceOf(CheckoutCartRejected.class);
        server.verify();
    }

    private CartClient client(RestClient.Builder builder) {
        CircuitBreakerRegistry circuitBreakers = CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .slidingWindowSize(20)
                .minimumNumberOfCalls(10)
                .recordException(error -> error instanceof CartServiceUnavailable)
                .build());
        RetryRegistry retries = RetryRegistry.of(RetryConfig.custom()
                .maxAttempts(2)
                .waitDuration(Duration.ofMillis(1))
                .retryOnException(error -> error instanceof CartServiceUnavailable)
                .build());
        return new CartClient(builder.baseUrl("http://cart").build(), circuitBreakers, retries);
    }
}
