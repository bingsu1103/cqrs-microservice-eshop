package com.ngogia.eshop.order.command.client;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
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

        var result = new CartClient(builder, "http://cart").validate("Bearer token", "correlation");
        assertThat(result.valid()).isTrue();
        server.verify();
    }

    @Test
    void mapsEmptyAndServerFailureToCheckoutRejection() {
        RestClient.Builder emptyBuilder = RestClient.builder();
        MockRestServiceServer emptyServer = MockRestServiceServer.bindTo(emptyBuilder).build();
        emptyServer.expect(requestTo("http://cart/api/v1/cart/validate")).andRespond(withNoContent());
        assertThatThrownBy(() -> new CartClient(emptyBuilder, "http://cart").validate("Bearer token", null))
                .isInstanceOf(CheckoutCartRejected.class).hasMessageContaining("no body");

        RestClient.Builder errorBuilder = RestClient.builder();
        MockRestServiceServer errorServer = MockRestServiceServer.bindTo(errorBuilder).build();
        errorServer.expect(requestTo("http://cart/api/v1/cart/validate")).andRespond(withServerError());
        assertThatThrownBy(() -> new CartClient(errorBuilder, "http://cart").validate("Bearer token", " "))
                .isInstanceOf(CheckoutCartRejected.class).hasMessageContaining("unavailable");
    }
}
