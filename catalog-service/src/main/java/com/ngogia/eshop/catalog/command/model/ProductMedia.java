package com.ngogia.eshop.catalog.command.model;

import java.util.Objects;

public record ProductMedia(String objectKey, String altText, int sortOrder) {
    public ProductMedia {
        objectKey = requireText(objectKey, "Media object key");
        altText = requireText(altText, "Media alt text");
        if (altText.length() > 200) {
            throw new IllegalArgumentException("Media alt text must not exceed 200 characters");
        }
        if (sortOrder < 0) {
            throw new IllegalArgumentException("Media sort order must not be negative");
        }
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field + " is required");
        if (value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value.trim();
    }
}
