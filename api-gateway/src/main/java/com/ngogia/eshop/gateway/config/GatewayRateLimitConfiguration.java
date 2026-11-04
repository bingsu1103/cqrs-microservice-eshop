package com.ngogia.eshop.gateway.config;

import com.ngogia.eshop.gateway.ratelimit.PrincipalOrIpKeyResolver;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GatewayRateLimitConfiguration {

    @Bean
    KeyResolver gatewayKeyResolver() {
        return new PrincipalOrIpKeyResolver();
    }
}
