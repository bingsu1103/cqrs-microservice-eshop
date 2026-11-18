package com.ngogia.eshop.cart.client;

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.ResourceAccessException;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class DownstreamClientsTest {
    private static final UUID PRODUCT = UUID.fromString("00000000-0000-0000-0000-000000000101");
    private static final UUID SKU = UUID.fromString("00000000-0000-0000-0000-000000000102");
    private RestClient.Builder builder;
    private MockRestServiceServer server;
    private CircuitBreakerRegistry circuitBreakers;
    private RetryRegistry retries;

    @BeforeEach
    void setUp() {
        builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        circuitBreakers = CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .slidingWindowSize(20)
                .minimumNumberOfCalls(10)
                .recordException(error -> error instanceof DownstreamServiceUnavailable)
                .ignoreException(error -> error instanceof ProductUnavailable
                        || error instanceof SkuUnavailable
                        || error instanceof DownstreamRequestRejected)
                .build());
        retries = RetryRegistry.of(RetryConfig.custom()
                .maxAttempts(2)
                .waitDuration(Duration.ofMillis(1))
                .retryOnException(error -> error instanceof DownstreamServiceUnavailable)
                .build());
    }

    @Test
    void catalogClientMapsProductAndErrorStatuses() {
        var client = catalogClient();
        server.expect(requestTo("http://catalog/api/v1/catalog/products/" + PRODUCT))
                .andRespond(withSuccess("""
                        {"productId":"%s","name":"Mouse","skus":[{"skuId":"%s","code":"M-1",
                        "optionValues":{},"priceAmount":100000,"currency":"VND"}],
                        "media":[{"objectKey":"mouse.webp","altText":"Mouse","sortOrder":1}],"version":3}
                        """.formatted(PRODUCT, SKU), MediaType.APPLICATION_JSON));
        assertThat(client.getActiveProduct(PRODUCT).requireSku(SKU).priceAmount()).isEqualTo(100_000);
        server.verify();

        builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = catalogClient();
        server.expect(requestTo("http://catalog/api/v1/catalog/products/" + PRODUCT))
                .andRespond(withStatus(org.springframework.http.HttpStatus.NOT_FOUND));
        CatalogClient notFoundClient = client;
        assertThatThrownBy(() -> notFoundClient.getActiveProduct(PRODUCT)).isInstanceOf(ProductUnavailable.class);

        builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = catalogClient();
        server.expect(ExpectedCount.twice(), requestTo("http://catalog/api/v1/catalog/products/" + PRODUCT))
                .andRespond(withServerError());
        CatalogClient failedClient = client;
        assertThatThrownBy(() -> failedClient.getActiveProduct(PRODUCT))
                .isInstanceOf(DownstreamServiceUnavailable.class);
    }

    @Test
    void inventoryClientMapsAvailabilityNotFoundAndEmptyBody() {
        var client = inventoryClient();
        server.expect(requestTo("http://inventory/api/v1/inventory/skus/" + SKU + "/availability"))
                .andRespond(withSuccess("""
                        {"skuId":"%s","onHand":8,"reserved":3,"available":5}
                        """.formatted(SKU), MediaType.APPLICATION_JSON));
        assertThat(client.availability(SKU).available()).isEqualTo(5);

        builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = inventoryClient();
        server.expect(requestTo("http://inventory/api/v1/inventory/skus/" + SKU + "/availability"))
                .andRespond(withStatus(org.springframework.http.HttpStatus.NOT_FOUND));
        InventoryClient notFoundClient = client;
        assertThatThrownBy(() -> notFoundClient.availability(SKU)).isInstanceOf(SkuUnavailable.class);

        builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = inventoryClient();
        server.expect(ExpectedCount.twice(),
                        requestTo("http://inventory/api/v1/inventory/skus/" + SKU + "/availability"))
                .andRespond(withNoContent());
        InventoryClient emptyClient = client;
        assertThatThrownBy(() -> emptyClient.availability(SKU))
                .isInstanceOf(DownstreamServiceUnavailable.class);
    }

    @Test
    void retriesCatalogServerFailureOnceThenReturnsSuccess() {
        server.expect(requestTo("http://catalog/api/v1/catalog/products/" + PRODUCT))
                .andRespond(withServerError());
        server.expect(requestTo("http://catalog/api/v1/catalog/products/" + PRODUCT))
                .andRespond(withSuccess("""
                        {"productId":"%s","name":"Mouse","skus":[{"skuId":"%s","code":"M-1",
                        "optionValues":{},"priceAmount":100000,"currency":"VND"}],"media":[],"version":3}
                        """.formatted(PRODUCT, SKU), MediaType.APPLICATION_JSON));

        assertThat(catalogClient().getActiveProduct(PRODUCT).name()).isEqualTo("Mouse");
        server.verify();
    }

    @Test
    void doesNotRetryCatalogNotFound() {
        server.expect(ExpectedCount.once(), requestTo("http://catalog/api/v1/catalog/products/" + PRODUCT))
                .andRespond(withStatus(org.springframework.http.HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> catalogClient().getActiveProduct(PRODUCT))
                .isInstanceOf(ProductUnavailable.class);
        server.verify();
    }

    @Test
    void doesNotRetryOrRecordCatalogClientRejection() {
        server.expect(ExpectedCount.once(), requestTo("http://catalog/api/v1/catalog/products/" + PRODUCT))
                .andRespond(withStatus(org.springframework.http.HttpStatus.FORBIDDEN));

        assertThatThrownBy(() -> catalogClient().getActiveProduct(PRODUCT))
                .isInstanceOf(DownstreamServiceUnavailable.class);

        assertThat(circuitBreakers.circuitBreaker("catalogClient").getMetrics()
                .getNumberOfBufferedCalls()).isZero();
        server.verify();
    }

    @Test
    void retriesCatalogTransportFailureInsideCircuitBreaker() {
        server.expect(requestTo("http://catalog/api/v1/catalog/products/" + PRODUCT))
                .andRespond(request -> { throw new ResourceAccessException("timeout"); });
        server.expect(requestTo("http://catalog/api/v1/catalog/products/" + PRODUCT))
                .andRespond(withSuccess("""
                        {"productId":"%s","name":"Mouse","skus":[{"skuId":"%s","code":"M-1",
                        "optionValues":{},"priceAmount":100000,"currency":"VND"}],"media":[],"version":3}
                        """.formatted(PRODUCT, SKU), MediaType.APPLICATION_JSON));

        assertThat(catalogClient().getActiveProduct(PRODUCT).name()).isEqualTo("Mouse");
        assertThat(circuitBreakers.circuitBreaker("catalogClient").getMetrics()
                .getNumberOfFailedCalls()).isEqualTo(1);
        server.verify();
    }

    @Test
    void openCatalogCircuitPreventsAnotherTransportCall() {
        circuitBreakers = CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .slidingWindowSize(2)
                .minimumNumberOfCalls(2)
                .failureRateThreshold(50)
                .recordException(error -> error instanceof DownstreamServiceUnavailable)
                .build());
        retries = RetryRegistry.of(RetryConfig.custom().maxAttempts(1).build());
        server.expect(ExpectedCount.twice(), requestTo("http://catalog/api/v1/catalog/products/" + PRODUCT))
                .andRespond(withServerError());
        CatalogClient client = catalogClient();

        assertThatThrownBy(() -> client.getActiveProduct(PRODUCT))
                .isInstanceOf(DownstreamServiceUnavailable.class);
        assertThatThrownBy(() -> client.getActiveProduct(PRODUCT))
                .isInstanceOf(DownstreamServiceUnavailable.class);
        assertThatThrownBy(() -> client.getActiveProduct(PRODUCT))
                .isInstanceOf(DownstreamServiceUnavailable.class);
        server.verify();
    }

    private CatalogClient catalogClient() {
        return new CatalogClient(builder.baseUrl("http://catalog").build(), circuitBreakers, retries);
    }

    private InventoryClient inventoryClient() {
        return new InventoryClient(builder.baseUrl("http://inventory").build(), circuitBreakers, retries);
    }
}
