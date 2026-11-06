package com.ngogia.eshop.order.command.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateOrderRequest(@NotNull @Valid AddressRequest shippingAddress) {
    public ShippingAddress toAddress() {
        return shippingAddress.toAddress();
    }

    public record AddressRequest(
            @NotBlank @Size(max = 120) String recipientName,
            @NotBlank @Size(max = 30) String phone,
            @NotBlank @Size(max = 200) String line1,
            @Size(max = 200) String line2,
            @NotBlank @Size(max = 100) String ward,
            @NotBlank @Size(max = 100) String district,
            @NotBlank @Size(max = 100) String province,
            @NotBlank @Size(min = 2, max = 2) String countryCode) {
        ShippingAddress toAddress() {
            return new ShippingAddress(recipientName, phone, line1, line2, ward, district, province, countryCode);
        }
    }
}
