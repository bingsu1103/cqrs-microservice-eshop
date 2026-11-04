package com.ngogia.eshop.catalog.command.model;

import com.ngogia.eshop.catalog.command.command.CreateProductCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record CreateProductRequest(
        @NotBlank @Size(max = 200) String name,
        @NotBlank @Size(max = 200)
        @Pattern(regexp = "^[a-z0-9]+(?:-[a-z0-9]+)*$") String slug,
        @Size(max = 10_000) String description,
        @NotNull UUID brandId,
        @NotNull UUID categoryId,
        @Size(max = 50) Map<@Size(max = 80) String, @Size(max = 500) String> attributes,
        @NotEmpty @Size(max = 100) List<@Valid CreateSkuRequest> skus
) {
    public CreateProductCommand toCommand(UUID productId, Instant occurredAt) {
        return new CreateProductCommand(
                productId,
                name,
                slug,
                description,
                brandId,
                categoryId,
                attributes,
                skus.stream().map(CreateSkuRequest::toProductSku).toList(),
                occurredAt
        );
    }

    public record CreateSkuRequest(
            @NotBlank @Size(max = 80) String code,
            @Size(max = 30) Map<@Size(max = 80) String, @Size(max = 200) String> optionValues,
            @Min(0) long priceAmount
    ) {
        ProductSku toProductSku() {
            return new ProductSku(UUID.randomUUID(), code, optionValues, priceAmount, "VND");
        }
    }
}
