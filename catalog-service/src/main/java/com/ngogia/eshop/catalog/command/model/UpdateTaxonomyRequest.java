package com.ngogia.eshop.catalog.command.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateTaxonomyRequest(@NotBlank @Size(max = 120) String name) {
}
