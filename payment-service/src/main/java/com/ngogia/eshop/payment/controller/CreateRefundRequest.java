package com.ngogia.eshop.payment.controller;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateRefundRequest(@Positive long amount,
                                  @NotBlank @Size(max = 255) String reason) {
}
