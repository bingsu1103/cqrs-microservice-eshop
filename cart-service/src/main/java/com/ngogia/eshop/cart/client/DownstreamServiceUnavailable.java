package com.ngogia.eshop.cart.client;

public class DownstreamServiceUnavailable extends RuntimeException {
    public DownstreamServiceUnavailable(String service, Throwable cause) {
        super(service + " is temporarily unavailable", cause);
    }
}
