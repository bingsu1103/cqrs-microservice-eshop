package com.ngogia.eshop.order.command.model;

import jakarta.validation.constraints.NotBlank;

public record OrderRecoveryRequest(@NotBlank String reason) {
}
