package com.ngogia.eshop.cart.repository;

import com.ngogia.eshop.cart.domain.Cart;

import java.util.function.UnaryOperator;

public interface CartRepository {
    Cart find(String ownerId);
    Cart mutate(String ownerId, UnaryOperator<Cart> mutation);
    void delete(String ownerId);
}
