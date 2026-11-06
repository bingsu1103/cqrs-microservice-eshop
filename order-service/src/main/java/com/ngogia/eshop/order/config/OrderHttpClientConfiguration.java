package com.ngogia.eshop.order.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class OrderHttpClientConfiguration {
    @Bean
    @ConditionalOnMissingBean
    RestClient.Builder orderRestClientBuilder() {
        return RestClient.builder();
    }
}
