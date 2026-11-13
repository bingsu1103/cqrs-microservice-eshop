package com.ngogia.eshop.payment.controller;

import jakarta.validation.constraints.NotBlank;

public record BraintreeCheckoutRequest(@NotBlank String paymentMethodNonce) {
}
