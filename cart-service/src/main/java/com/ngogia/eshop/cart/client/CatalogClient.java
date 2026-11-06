package com.ngogia.eshop.cart.client;

import org.springframework.http.HttpStatusCode;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.UUID;

@Component
public class CatalogClient {
    private final RestClient client;

    public CatalogClient(@Qualifier("catalogRestClient") RestClient catalogRestClient) {
        this.client = catalogRestClient;
    }

    public CatalogProduct getActiveProduct(UUID productId) {
        try {
            CatalogProduct product = client.get()
                    .uri("/api/v1/catalog/products/{productId}", productId)
                    .retrieve()
                    .onStatus(status -> status.value() == 404, (request, response) -> {
                        throw new ProductUnavailable(productId);
                    })
                    .onStatus(HttpStatusCode::isError, (request, response) -> {
                        throw new DownstreamServiceUnavailable("Catalog Service", null);
                    })
                    .body(CatalogProduct.class);
            if (product == null) throw new DownstreamServiceUnavailable("Catalog Service", null);
            return product;
        } catch (ProductUnavailable | DownstreamServiceUnavailable exception) {
            throw exception;
        } catch (RestClientException exception) {
            throw new DownstreamServiceUnavailable("Catalog Service", exception);
        }
    }
}
