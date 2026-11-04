package com.ngogia.eshop.inventory.controller;

import com.ngogia.eshop.inventory.service.RequestMetadata;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.UUID;

final class RequestMetadataFactory {

    private RequestMetadataFactory() {
    }

    static RequestMetadata from(Authentication authentication, String correlationHeader) {
        String actor = authentication instanceof JwtAuthenticationToken jwt
                ? jwt.getToken().getSubject() : authentication.getName();
        UUID correlationId = correlationHeader == null || correlationHeader.isBlank()
                ? UUID.randomUUID() : UUID.fromString(correlationHeader);
        return new RequestMetadata(actor, correlationId);
    }
}
