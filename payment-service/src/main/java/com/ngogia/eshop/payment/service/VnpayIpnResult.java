package com.ngogia.eshop.payment.service;

import com.fasterxml.jackson.annotation.JsonProperty;

public record VnpayIpnResult(@JsonProperty("RspCode") String responseCode,
                             @JsonProperty("Message") String message) {
}
