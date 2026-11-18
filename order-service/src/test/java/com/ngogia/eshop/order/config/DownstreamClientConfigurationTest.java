package com.ngogia.eshop.order.config;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.net.http.HttpClient;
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
}
