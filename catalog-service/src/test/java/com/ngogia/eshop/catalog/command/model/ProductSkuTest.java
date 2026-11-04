package com.ngogia.eshop.catalog.command.model;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class ProductSkuTest {

    @Test
    void normalizesSkuAndMakesAttributesImmutable() {
        ProductSku sku = new ProductSku(UUID.randomUUID(), " kb-1 ", null, 0, "vnd");

        assertThat(sku.code()).isEqualTo("KB-1");
        assertThat(sku.currency()).isEqualTo("VND");
        assertThat(sku.optionValues()).isEqualTo(Map.of());
    }

    @Test
    void rejectsInvalidPriceAndCurrency() {
        assertThatIllegalArgumentException().isThrownBy(() ->
                new ProductSku(UUID.randomUUID(), "KB", Map.of(), -1, "VND"));
        assertThatIllegalArgumentException().isThrownBy(() ->
                new ProductSku(UUID.randomUUID(), "KB", Map.of(), 1, "VN"));
        assertThatIllegalArgumentException().isThrownBy(() ->
                new ProductSku(UUID.randomUUID(), " ", Map.of(), 1, "VND"));
        assertThatIllegalArgumentException().isThrownBy(() ->
                new ProductSku(UUID.randomUUID(), null, Map.of(), 1, "VND"));
    }
}
