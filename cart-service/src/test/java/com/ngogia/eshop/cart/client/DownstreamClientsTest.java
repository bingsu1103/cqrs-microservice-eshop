package com.ngogia.eshop.cart.client;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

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

    @BeforeEach
    void setUp() {
        builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
    }

    @Test
    void catalogClientMapsProductAndErrorStatuses() {
        var client = new CatalogClient(builder.baseUrl("http://catalog").build());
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
        client = new CatalogClient(builder.baseUrl("http://catalog").build());
        server.expect(requestTo("http://catalog/api/v1/catalog/products/" + PRODUCT))
                .andRespond(withStatus(org.springframework.http.HttpStatus.NOT_FOUND));
        CatalogClient notFoundClient = client;
        assertThatThrownBy(() -> notFoundClient.getActiveProduct(PRODUCT)).isInstanceOf(ProductUnavailable.class);

        builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new CatalogClient(builder.baseUrl("http://catalog").build());
        server.expect(requestTo("http://catalog/api/v1/catalog/products/" + PRODUCT)).andRespond(withServerError());
        CatalogClient failedClient = client;
        assertThatThrownBy(() -> failedClient.getActiveProduct(PRODUCT))
                .isInstanceOf(DownstreamServiceUnavailable.class);
    }

    @Test
    void inventoryClientMapsAvailabilityNotFoundAndEmptyBody() {
        var client = new InventoryClient(builder.baseUrl("http://inventory").build());
        server.expect(requestTo("http://inventory/api/v1/inventory/skus/" + SKU + "/availability"))
                .andRespond(withSuccess("""
                        {"skuId":"%s","onHand":8,"reserved":3,"available":5}
                        """.formatted(SKU), MediaType.APPLICATION_JSON));
        assertThat(client.availability(SKU).available()).isEqualTo(5);

        builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new InventoryClient(builder.baseUrl("http://inventory").build());
        server.expect(requestTo("http://inventory/api/v1/inventory/skus/" + SKU + "/availability"))
                .andRespond(withStatus(org.springframework.http.HttpStatus.NOT_FOUND));
        InventoryClient notFoundClient = client;
        assertThatThrownBy(() -> notFoundClient.availability(SKU)).isInstanceOf(SkuUnavailable.class);

        builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new InventoryClient(builder.baseUrl("http://inventory").build());
        server.expect(requestTo("http://inventory/api/v1/inventory/skus/" + SKU + "/availability"))
                .andRespond(withNoContent());
        InventoryClient emptyClient = client;
        assertThatThrownBy(() -> emptyClient.availability(SKU))
                .isInstanceOf(DownstreamServiceUnavailable.class);
    }
}
