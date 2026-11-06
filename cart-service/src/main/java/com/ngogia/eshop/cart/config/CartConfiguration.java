package com.ngogia.eshop.cart.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class CartConfiguration {
    @Bean
    Clock cartClock() {
        return Clock.systemUTC();
    }
}
