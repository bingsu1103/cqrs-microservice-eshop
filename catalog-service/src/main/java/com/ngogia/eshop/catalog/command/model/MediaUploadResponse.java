package com.ngogia.eshop.catalog.command.model;

import java.time.Instant;
import java.util.Map;

public record MediaUploadResponse(
        String objectKey,
        String uploadUrl,
        Map<String, String> requiredHeaders,
        Instant expiresAt
) {
}
