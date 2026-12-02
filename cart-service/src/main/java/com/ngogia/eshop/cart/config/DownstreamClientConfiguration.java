package com.ngogia.eshop.cart.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class DownstreamClientConfiguration {

    @Bean
    RestClient catalogRestClient(@Qualifier("downstreamRestClientBuilder") RestClient.Builder builder,
                                 @Value("${eshop.clients.catalog-url}") String baseUrl,
                                 @Value("${eshop.clients.connect-timeout}") Duration connectTimeout,
                                 @Value("${eshop.clients.read-timeout}") Duration readTimeout) {
        return client(builder, baseUrl, connectTimeout, readTimeout);
    }

    @Bean
    RestClient inventoryRestClient(@Qualifier("downstreamRestClientBuilder") RestClient.Builder builder,
                                   @Value("${eshop.clients.inventory-url}") String baseUrl,
                                   @Value("${eshop.clients.connect-timeout}") Duration connectTimeout,
                                   @Value("${eshop.clients.read-timeout}") Duration readTimeout) {
        return client(builder, baseUrl, connectTimeout, readTimeout);
    }

    private RestClient client(RestClient.Builder builder, String baseUrl,
                              Duration connectTimeout, Duration readTimeout) {
        var httpClient = HttpClient.newBuilder().connectTimeout(connectTimeout).build();
        var requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(readTimeout);
        return builder.clone()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }
}
