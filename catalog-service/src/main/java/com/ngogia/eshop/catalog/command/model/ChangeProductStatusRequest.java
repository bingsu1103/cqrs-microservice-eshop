package com.ngogia.eshop.catalog.command.model;

import com.ngogia.eshop.catalog.shared.model.ProductStatus;
import jakarta.validation.constraints.NotNull;

public record ChangeProductStatusRequest(@NotNull ProductStatus status) {
}
