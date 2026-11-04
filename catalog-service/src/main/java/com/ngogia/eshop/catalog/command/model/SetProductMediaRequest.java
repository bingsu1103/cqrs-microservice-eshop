package com.ngogia.eshop.catalog.command.model;

import com.ngogia.eshop.catalog.command.command.SetProductMediaCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SetProductMediaRequest(
        @NotNull @Size(max = 10) List<@Valid MediaItem> media
) {
    public SetProductMediaCommand toCommand(UUID productId, Instant occurredAt) {
        return new SetProductMediaCommand(
                productId,
                media.stream().map(item -> new ProductMedia(
                        item.objectKey(), item.altText(), item.sortOrder()
                )).toList(),
                occurredAt
        );
    }

    public record MediaItem(
            @NotBlank @Size(max = 500) String objectKey,
            @NotBlank @Size(max = 200) String altText,
            @PositiveOrZero @Max(100) int sortOrder
    ) {
    }
}
