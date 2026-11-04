package com.ngogia.eshop.catalog.command.controller;

import com.ngogia.eshop.catalog.command.data.MediaUploadService;
import com.ngogia.eshop.catalog.command.model.CreateMediaUploadRequest;
import com.ngogia.eshop.catalog.command.model.MediaUploadResponse;
import com.ngogia.eshop.catalog.command.model.ProductCommandResponse;
import com.ngogia.eshop.catalog.command.model.SetProductMediaRequest;
import jakarta.validation.Valid;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;
import java.time.Clock;
import java.time.Instant;

@RestController
@RequestMapping("/api/v1/admin/products/{productId}/media")
public class ProductMediaController {
    private final MediaUploadService uploadService;
    private final CommandGateway commandGateway;
    private final Clock clock;

    public ProductMediaController(MediaUploadService uploadService, CommandGateway commandGateway, Clock clock) {
        this.uploadService = uploadService;
        this.commandGateway = commandGateway;
        this.clock = clock;
    }

    @PostMapping("/upload-url")
    MediaUploadResponse createUpload(
            @PathVariable UUID productId,
            @Valid @RequestBody CreateMediaUploadRequest request
    ) {
        return uploadService.createUpload(productId, request);
    }

    @PutMapping
    ProductCommandResponse setMedia(
            @PathVariable UUID productId,
            @Valid @RequestBody SetProductMediaRequest request
    ) {
        commandGateway.sendAndWait(request.toCommand(productId, Instant.now(clock)));
        return new ProductCommandResponse(productId);
    }
}
