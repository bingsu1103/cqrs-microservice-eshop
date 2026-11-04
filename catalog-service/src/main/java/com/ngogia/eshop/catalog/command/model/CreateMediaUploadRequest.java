package com.ngogia.eshop.catalog.command.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record CreateMediaUploadRequest(
        @NotBlank String contentType,
        @Min(1) @Max(10_485_760) long contentLength
) {
}
