package com.ngogia.eshop.order.command.model;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

class OrderModelValidationTest {
    private final UUID productId = UUID.randomUUID();
    private final UUID skuId = UUID.randomUUID();

    @Test
    void normalizesLineAndAddress() {
        var line = new OrderLineSnapshot(productId, skuId, " Keyboard ", " kb-1 ", null,
                100, "vnd", 2);
        assertThat(line).satisfies(value -> {
            assertThat(value.productName()).isEqualTo("Keyboard");
            assertThat(value.skuCode()).isEqualTo("KB-1");
            assertThat(value.optionValues()).isEmpty();
            assertThat(value.currency()).isEqualTo("VND");
            assertThat(value.lineTotal()).isEqualTo(200);
        });
        var address = new ShippingAddress(" A ", " 0900 ", " Line ", null,
                " Ward ", " District ", " Province ", "vn");
        assertThat(address.line2()).isEmpty();
        assertThat(address.countryCode()).isEqualTo("VN");
    }

    @Test
    void rejectsInvalidLineFields() {
        assertThatNullPointerException().isThrownBy(() -> line(null, skuId, "Name", "SKU", 1, "VND", 1));
        assertThatNullPointerException().isThrownBy(() -> line(productId, null, "Name", "SKU", 1, "VND", 1));
        assertThatIllegalArgumentException().isThrownBy(() -> line(productId, skuId, " ", "SKU", 1, "VND", 1));
        assertThatIllegalArgumentException().isThrownBy(() -> line(productId, skuId, "Name", " ", 1, "VND", 1));
        assertThatIllegalArgumentException().isThrownBy(() -> line(productId, skuId, "Name", "SKU", -1, "VND", 1));
        assertThatIllegalArgumentException().isThrownBy(() -> line(productId, skuId, "Name", "SKU", 1, " ", 1));
        assertThatIllegalArgumentException().isThrownBy(() -> line(productId, skuId, "Name", "SKU", 1, "VN", 1));
        assertThatIllegalArgumentException().isThrownBy(() -> line(productId, skuId, "Name", "SKU", 1, "VND", 0));
    }

    @Test
    void rejectsInvalidAddressFields() {
        assertThatIllegalArgumentException().isThrownBy(() -> address(" ", "0900", "Line", "Ward", "District", "Province", "VN"));
        assertThatIllegalArgumentException().isThrownBy(() -> address("A", " ", "Line", "Ward", "District", "Province", "VN"));
        assertThatIllegalArgumentException().isThrownBy(() -> address("A", "0900", " ", "Ward", "District", "Province", "VN"));
        assertThatIllegalArgumentException().isThrownBy(() -> address("A", "0900", "Line", " ", "District", "Province", "VN"));
        assertThatIllegalArgumentException().isThrownBy(() -> address("A", "0900", "Line", "Ward", " ", "Province", "VN"));
        assertThatIllegalArgumentException().isThrownBy(() -> address("A", "0900", "Line", "Ward", "District", " ", "VN"));
        assertThatIllegalArgumentException().isThrownBy(() -> address("A", "0900", "Line", "Ward", "District", "Province", "VNM"));
    }

    private OrderLineSnapshot line(UUID product, UUID sku, String name, String code,
                                   long price, String currency, int quantity) {
        return new OrderLineSnapshot(product, sku, name, code, Map.of(), price, currency, quantity);
    }

    private ShippingAddress address(String recipient, String phone, String line, String ward,
                                    String district, String province, String country) {
        return new ShippingAddress(recipient, phone, line, "", ward, district, province, country);
    }
}
