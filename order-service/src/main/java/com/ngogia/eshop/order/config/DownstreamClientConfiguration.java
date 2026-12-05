package com.ngogia.eshop.order.config;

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
    @Qualifier("cartRestClient")
    RestClient cartRestClient(@Qualifier("downstreamRestClientBuilder") RestClient.Builder builder,
                              @Value("${eshop.clients.cart-url}") String baseUrl,
                              @Value("${eshop.clients.connect-timeout}") Duration connectTimeout,
                              @Value("${eshop.clients.read-timeout}") Duration readTimeout) {
        return builder.clone()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory(connectTimeout, readTimeout))
                .build();
    }

    JdkClientHttpRequestFactory requestFactory(Duration connectTimeout, Duration readTimeout) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(connectTimeout).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(readTimeout);
        return requestFactory;
    }
}
