package com.ngogia.eshop.cart.client;

final class DownstreamRequestRejected extends RuntimeException {
    DownstreamRequestRejected(String service) {
        super(service + " rejected the request");
    }
}
