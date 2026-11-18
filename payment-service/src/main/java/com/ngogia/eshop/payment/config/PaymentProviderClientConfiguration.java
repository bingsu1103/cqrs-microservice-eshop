package com.ngogia.eshop.payment.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class PaymentProviderClientConfiguration {

    @Bean
    @Qualifier("vnpayRestClient")
    RestClient vnpayRestClient(RestClient.Builder builder,
                               @Value("${eshop.vnpay.api-url}") String apiUrl,
                               @Value("${eshop.vnpay.connect-timeout}") Duration connectTimeout,
                               @Value("${eshop.vnpay.read-timeout}") Duration readTimeout) {
        return builder.baseUrl(apiUrl).requestFactory(requestFactory(connectTimeout, readTimeout)).build();
    }

    JdkClientHttpRequestFactory requestFactory(Duration connectTimeout, Duration readTimeout) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(connectTimeout).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(readTimeout);
        return requestFactory;
    }
}
