package com.ngogia.eshop.notification.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class NotificationConfiguration {
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
