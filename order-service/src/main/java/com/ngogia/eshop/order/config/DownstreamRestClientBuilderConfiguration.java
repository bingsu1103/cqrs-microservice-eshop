package com.ngogia.eshop.order.config;

import org.springframework.boot.restclient.autoconfigure.RestClientBuilderConfigurer;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
class DownstreamRestClientBuilderConfiguration {

    @Bean(name = "downstreamRestClientBuilder", defaultCandidate = false)
    @Profile("eureka")
    @LoadBalanced
    RestClient.Builder discoveryRestClientBuilder(RestClientBuilderConfigurer configurer) {
        return configurer.configure(RestClient.builder());
    }

    @Bean(name = "downstreamRestClientBuilder", defaultCandidate = false)
    @Profile("!eureka")
    RestClient.Builder directRestClientBuilder(RestClientBuilderConfigurer configurer) {
        return configurer.configure(RestClient.builder());
    }
}
