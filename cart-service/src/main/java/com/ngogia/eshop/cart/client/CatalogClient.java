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
public class CatalogClient {
    private final RestClient client;
    private final CircuitBreaker circuitBreaker;
    private final Retry retry;

    public CatalogClient(@Qualifier("catalogRestClient") RestClient catalogRestClient,
                         CircuitBreakerRegistry circuitBreakers,
                         RetryRegistry retries) {
        this.client = catalogRestClient;
        this.circuitBreaker = circuitBreakers.circuitBreaker("catalogClient");
        this.retry = retries.retry("catalogClient");
    }

    public CatalogProduct getActiveProduct(UUID productId) {
        Supplier<CatalogProduct> protectedCall = Retry.decorateSupplier(retry,
                CircuitBreaker.decorateSupplier(circuitBreaker, () -> fetchActiveProduct(productId)));
        try {
            return protectedCall.get();
        } catch (ProductUnavailable | DownstreamServiceUnavailable exception) {
            throw exception;
        } catch (DownstreamRequestRejected exception) {
            throw new DownstreamServiceUnavailable("Catalog Service", exception);
        } catch (CallNotPermittedException exception) {
            throw new DownstreamServiceUnavailable("Catalog Service", exception);
        } catch (RestClientException exception) {
            throw new DownstreamServiceUnavailable("Catalog Service", exception);
        }
    }

    private CatalogProduct fetchActiveProduct(UUID productId) {
        try {
            CatalogProduct product = client.get()
                .uri("/api/v1/catalog/products/{productId}", productId)
                .retrieve()
                .onStatus(status -> status.value() == 404, (request, response) -> {
                    throw new ProductUnavailable(productId);
                })
                .onStatus(HttpStatusCode::is4xxClientError, (request, response) -> {
                    throw new DownstreamRequestRejected("Catalog Service");
                })
                .onStatus(HttpStatusCode::is5xxServerError, (request, response) -> {
                    throw new DownstreamServiceUnavailable("Catalog Service", null);
                })
                .body(CatalogProduct.class);
            if (product == null) throw new DownstreamServiceUnavailable("Catalog Service", null);
            return product;
        } catch (ProductUnavailable | DownstreamRequestRejected | DownstreamServiceUnavailable exception) {
            throw exception;
        } catch (RestClientException exception) {
            throw new DownstreamServiceUnavailable("Catalog Service", exception);
        }
    }
}
