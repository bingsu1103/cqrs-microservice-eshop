package com.ngogia.eshop.cart.client;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import org.springframework.http.HttpStatusCode;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.UUID;
import java.util.function.Supplier;

@Component
public class InventoryClient {
    private final RestClient client;
    private final CircuitBreaker circuitBreaker;
    private final Retry retry;

    public InventoryClient(@Qualifier("inventoryRestClient") RestClient inventoryRestClient,
                           CircuitBreakerRegistry circuitBreakers,
                           RetryRegistry retries) {
        this.client = inventoryRestClient;
        this.circuitBreaker = circuitBreakers.circuitBreaker("inventoryClient");
        this.retry = retries.retry("inventoryClient");
    }

    public InventoryAvailability availability(UUID skuId) {
        Supplier<InventoryAvailability> protectedCall = Retry.decorateSupplier(retry,
                CircuitBreaker.decorateSupplier(circuitBreaker, () -> fetchAvailability(skuId)));
        try {
            return protectedCall.get();
        } catch (SkuUnavailable | DownstreamServiceUnavailable exception) {
            throw exception;
        } catch (DownstreamRequestRejected exception) {
            throw new DownstreamServiceUnavailable("Inventory Service", exception);
        } catch (CallNotPermittedException exception) {
            throw new DownstreamServiceUnavailable("Inventory Service", exception);
        } catch (RestClientException exception) {
            throw new DownstreamServiceUnavailable("Inventory Service", exception);
        }
    }

    private InventoryAvailability fetchAvailability(UUID skuId) {
        try {
            InventoryAvailability result = client.get()
                .uri("/api/v1/inventory/skus/{skuId}/availability", skuId)
                .retrieve()
                .onStatus(status -> status.value() == 404, (request, response) -> {
                    throw new SkuUnavailable(skuId);
                })
                .onStatus(HttpStatusCode::is4xxClientError, (request, response) -> {
                    throw new DownstreamRequestRejected("Inventory Service");
                })
                .onStatus(HttpStatusCode::is5xxServerError, (request, response) -> {
                    throw new DownstreamServiceUnavailable("Inventory Service", null);
                })
                .body(InventoryAvailability.class);
            if (result == null) throw new DownstreamServiceUnavailable("Inventory Service", null);
            return result;
        } catch (SkuUnavailable | DownstreamRequestRejected | DownstreamServiceUnavailable exception) {
            throw exception;
        } catch (RestClientException exception) {
            throw new DownstreamServiceUnavailable("Inventory Service", exception);
        }
    }
}
