package com.ngogia.eshop.cart.controller;

import com.ngogia.eshop.cart.dto.AddCartItemRequest;
import com.ngogia.eshop.cart.dto.CartResponse;
import com.ngogia.eshop.cart.dto.CartValidationResponse;
import com.ngogia.eshop.cart.dto.UpdateCartItemRequest;
import com.ngogia.eshop.cart.service.CartService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/cart")
public class CartController {
    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public CartResponse get(@AuthenticationPrincipal Jwt jwt) {
        return cartService.get(jwt.getSubject());
    }

    @PostMapping("/items")
    public CartResponse add(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AddCartItemRequest request) {
        return cartService.add(jwt.getSubject(), request.productId(), request.skuId(), request.quantity());
    }

    @PutMapping("/items/{skuId}")
    public CartResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID skuId,
                               @Valid @RequestBody UpdateCartItemRequest request) {
        return cartService.updateQuantity(jwt.getSubject(), skuId, request.quantity());
    }

    @DeleteMapping("/items/{skuId}")
    public CartResponse remove(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID skuId) {
        return cartService.remove(jwt.getSubject(), skuId);
    }

    @DeleteMapping
    public ResponseEntity<Void> clear(@AuthenticationPrincipal Jwt jwt) {
        cartService.clear(jwt.getSubject());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/validate")
    public CartValidationResponse validate(@AuthenticationPrincipal Jwt jwt) {
        return cartService.validateForCheckout(jwt.getSubject());
    }
}
