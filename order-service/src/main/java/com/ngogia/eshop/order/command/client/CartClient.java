package com.ngogia.eshop.order.command.client;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class CartClient {
    private final RestClient client;

    public CartClient(@Qualifier("downstreamRestClientBuilder") RestClient.Builder builder,
                      @Value("${eshop.clients.cart-url}") String baseUrl) {
        this.client = builder.clone().baseUrl(baseUrl).build();
    }

    public CartValidationSnapshot validate(String bearerToken, String correlationId) {
        try {
            var request = client.post().uri("/api/v1/cart/validate")
                    .header(HttpHeaders.AUTHORIZATION, bearerToken);
            if (correlationId != null && !correlationId.isBlank()) {
                request.header("X-Correlation-ID", correlationId);
            }
            CartValidationSnapshot result = request.retrieve().body(CartValidationSnapshot.class);
            if (result == null) throw new CheckoutCartRejected("Cart validation returned no body");
            return result;
        } catch (RestClientException exception) {
            throw new CheckoutCartRejected("Cart validation is unavailable");
        }
    }
}
