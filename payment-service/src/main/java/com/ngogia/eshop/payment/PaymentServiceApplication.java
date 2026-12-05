package com.ngogia.eshop.payment;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class PaymentServiceApplication {
    public static void main(String[] args) {
        disableTransparentPostReplay();
        SpringApplication.run(PaymentServiceApplication.class, args);
    }

    static void disableTransparentPostReplay() {
        System.setProperty("sun.net.http.retryPost", "false");
    }
}
