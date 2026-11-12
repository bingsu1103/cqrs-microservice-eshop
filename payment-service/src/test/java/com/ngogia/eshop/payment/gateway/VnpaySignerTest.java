package com.ngogia.eshop.payment.gateway;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class VnpaySignerTest {
    @Test
    void canonicalizesOnlyNonBlankVnpayFieldsAndVerifiesConstantTimeHash() {
        Map<String, String> values = new HashMap<>();
        values.put("vnp_TxnRef", "abc 123");
        values.put("vnp_Amount", "10000");
        values.put("ignored", "x");
        values.put("vnp_Blank", "");
        String canonical = VnpaySigner.canonicalize(values);
        values.put("vnp_SecureHash", VnpaySigner.hmacSha512("secret", canonical));

        assertThat(canonical).isEqualTo("vnp_Amount=10000&vnp_TxnRef=abc+123");
        assertThat(VnpaySigner.verify(values, "secret")).isTrue();
        values.put("vnp_SecureHash", "bad");
        assertThat(VnpaySigner.verify(values, "secret")).isFalse();
        values.remove("vnp_SecureHash");
        assertThat(VnpaySigner.verify(values, "secret")).isFalse();
    }
}
