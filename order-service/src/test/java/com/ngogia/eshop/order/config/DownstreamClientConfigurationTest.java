package com.ngogia.eshop.order.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class DownstreamClientConfigurationTest {

    @Test
    void configuresCartConnectAndReadTimeouts() {
        var factory = new DownstreamClientConfiguration()
                .requestFactory(Duration.ofSeconds(2), Duration.ofSeconds(5));
        HttpClient httpClient = (HttpClient) ReflectionTestUtils.getField(factory, "httpClient");

        assertThat(httpClient).isNotNull();
        assertThat(httpClient.connectTimeout()).contains(Duration.ofSeconds(2));
        assertThat(ReflectionTestUtils.getField(factory, "readTimeout"))
                .isEqualTo(Duration.ofSeconds(5));
    }

    @Test
    void usesTheDownstreamBuilderThatCarriesDiscoveryInterceptors() {
        new ApplicationContextRunner()
                .withInitializer(context -> context.getBeanFactory()
                        .setConversionService(ApplicationConversionService.getSharedInstance()))
                .withUserConfiguration(DownstreamClientConfiguration.class, TestRestClientBuilders.class)
                .withPropertyValues("eshop.clients.cart-url=http://cart-service",
                        "eshop.clients.connect-timeout=2s", "eshop.clients.read-timeout=5s")
                .run(context -> {
                    RestClient cart = context.getBean("cartRestClient", RestClient.class);
                    assertThat(cart.post().uri("/api/v1/cart/validate").retrieve().body(String.class))
                            .isEqualTo("http://cart-service/api/v1/cart/validate");
                });
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class TestRestClientBuilders {
        @Bean
        RestClient.Builder defaultRestClientBuilder() {
            return RestClient.builder().requestInterceptor((request, body, execution) ->
                    new MockClientHttpResponse(new byte[0], HttpStatus.SERVICE_UNAVAILABLE));
        }

        @Bean(defaultCandidate = false)
        RestClient.Builder downstreamRestClientBuilder() {
            return RestClient.builder().requestInterceptor((request, body, execution) ->
                    new MockClientHttpResponse(request.getURI().toString().getBytes(StandardCharsets.UTF_8),
                            HttpStatus.OK));
        }
    }
}
