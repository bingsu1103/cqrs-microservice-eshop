package com.ngogia.eshop.order.command.model;

public record ShippingAddress(
        String recipientName,
        String phone,
        String line1,
        String line2,
        String ward,
        String district,
        String province,
        String countryCode
) {
    public ShippingAddress {
        recipientName = required(recipientName, "Recipient name");
        phone = required(phone, "Phone");
        line1 = required(line1, "Address line 1");
        line2 = line2 == null ? "" : line2.strip();
        ward = required(ward, "Ward");
        district = required(district, "District");
        province = required(province, "Province");
        countryCode = required(countryCode, "Country code").toUpperCase(java.util.Locale.ROOT);
        if (countryCode.length() != 2) throw new IllegalArgumentException("Country code must contain 2 characters");
    }

    private static String required(String value, String field) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(field + " is required");
        return value.strip();
    }
}
