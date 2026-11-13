package com.ngogia.eshop.payment.controller;

import com.ngogia.eshop.payment.service.BraintreeCheckoutDetails;
import com.ngogia.eshop.payment.service.BraintreeCheckoutResult;
import com.ngogia.eshop.payment.service.BraintreeCheckoutService;
import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments/braintree")
@ConditionalOnProperty(name = "eshop.payment.provider", havingValue = "BRAINTREE", matchIfMissing = true)
public class BraintreeCheckoutController {
    private final BraintreeCheckoutService service;

    public BraintreeCheckoutController(BraintreeCheckoutService service) {
        this.service = service;
    }

    @GetMapping("/{providerReference}/client-token")
    BraintreeCheckoutDetails details(@PathVariable String providerReference) {
        return service.details(providerReference);
    }

    @PostMapping("/{providerReference}/checkout")
    BraintreeCheckoutResult checkout(@PathVariable String providerReference,
                                     @Valid @RequestBody BraintreeCheckoutRequest request) {
        return service.checkout(providerReference, request.paymentMethodNonce());
    }
}
