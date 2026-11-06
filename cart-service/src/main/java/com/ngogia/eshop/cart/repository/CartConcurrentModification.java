package com.ngogia.eshop.cart.repository;

public class CartConcurrentModification extends RuntimeException {
    public CartConcurrentModification() {
        super("Cart was modified concurrently; retry the request");
    }
}
