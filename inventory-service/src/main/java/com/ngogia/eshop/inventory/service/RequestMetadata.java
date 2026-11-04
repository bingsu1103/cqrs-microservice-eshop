package com.ngogia.eshop.inventory.service;

import java.util.UUID;

public record RequestMetadata(String actorId, UUID correlationId) {
    public RequestMetadata {
        if (actorId == null || actorId.isBlank()) throw new IllegalArgumentException("actorId is required");
        if (correlationId == null) throw new IllegalArgumentException("correlationId is required");
    }
}
