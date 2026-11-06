package com.ngogia.eshop.cart.client;

import org.springframework.http.HttpStatusCode;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.UUID;

@Component
public class InventoryClient {
    private final RestClient client;

    public InventoryClient(@Qualifier("inventoryRestClient") RestClient inventoryRestClient) {
        this.client = inventoryRestClient;
    }

    public InventoryAvailability availability(UUID skuId) {
        try {
            InventoryAvailability result = client.get()
                    .uri("/api/v1/inventory/skus/{skuId}/availability", skuId)
                    .retrieve()
                    .onStatus(status -> status.value() == 404, (request, response) -> {
                        throw new SkuUnavailable(skuId);
                    })
                    .onStatus(HttpStatusCode::isError, (request, response) -> {
                        throw new DownstreamServiceUnavailable("Inventory Service", null);
                    })
                    .body(InventoryAvailability.class);
            if (result == null) throw new DownstreamServiceUnavailable("Inventory Service", null);
            return result;
        } catch (SkuUnavailable | DownstreamServiceUnavailable exception) {
            throw exception;
        } catch (RestClientException exception) {
            throw new DownstreamServiceUnavailable("Inventory Service", exception);
        }
    }
}
