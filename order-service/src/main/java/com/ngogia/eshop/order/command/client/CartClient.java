package com.ngogia.eshop.order.command.client;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.ResourceAccessException;

import java.util.function.Supplier;

@Component
public class CartClient {
    private final RestClient client;
    private final CircuitBreaker circuitBreaker;
    private final Retry retry;

    public CartClient(@Qualifier("cartRestClient") RestClient client,
                      CircuitBreakerRegistry circuitBreakers,
                      RetryRegistry retries) {
        this.client = client;
        this.circuitBreaker = circuitBreakers.circuitBreaker("cartValidationClient");
        this.retry = retries.retry("cartValidationClient");
    }

    public CartValidationSnapshot validate(String bearerToken, String correlationId) {
        Supplier<CartValidationSnapshot> protectedCall = Retry.decorateSupplier(retry,
                CircuitBreaker.decorateSupplier(circuitBreaker,
                        () -> requestValidation(bearerToken, correlationId)));
        try {
            return protectedCall.get();
        } catch (CheckoutCartRejected exception) {
            throw exception;
        } catch (CartServiceUnavailable exception) {
            throw new CheckoutCartRejected("Cart validation is unavailable");
        } catch (CallNotPermittedException | RestClientException exception) {
            throw new CheckoutCartRejected("Cart validation is unavailable");
        }
    }

    private CartValidationSnapshot requestValidation(String bearerToken, String correlationId) {
        try {
            var request = client.post().uri("/api/v1/cart/validate")
                    .header(HttpHeaders.AUTHORIZATION, bearerToken);
            if (correlationId != null && !correlationId.isBlank()) {
                request.header("X-Correlation-ID", correlationId);
            }
            CartValidationSnapshot result = request.retrieve()
                .onStatus(HttpStatusCode::is4xxClientError, (ignoredRequest, ignoredResponse) -> {
                    throw new CheckoutCartRejected("Cart validation request was rejected");
                })
                .onStatus(HttpStatusCode::is5xxServerError, (ignoredRequest, ignoredResponse) -> {
                    throw new CartServiceUnavailable(null);
                })
                .body(CartValidationSnapshot.class);
            if (result == null) {
                throw new CheckoutCartRejected("Cart validation returned no body");
            }
            return result;
        } catch (CheckoutCartRejected | CartServiceUnavailable exception) {
            throw exception;
        } catch (ResourceAccessException exception) {
            throw new CartServiceUnavailable(exception);
        }
    }
}
