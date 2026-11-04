package com.ngogia.eshop.catalog.command.controller;

import com.ngogia.eshop.catalog.command.command.ChangeProductStatusCommand;
import com.ngogia.eshop.catalog.command.model.ChangeProductStatusRequest;
import com.ngogia.eshop.catalog.command.model.CreateProductRequest;
import com.ngogia.eshop.catalog.command.model.ProductCommandResponse;
import com.ngogia.eshop.catalog.command.model.UpdateProductRequest;
import jakarta.validation.Valid;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/products")
public class ProductCommandController {

    private final CommandGateway commandGateway;
    private final Clock clock;

    public ProductCommandController(CommandGateway commandGateway, Clock clock) {
        this.commandGateway = commandGateway;
        this.clock = clock;
    }

    @PostMapping
    public ResponseEntity<ProductCommandResponse> create(@Valid @RequestBody CreateProductRequest request) {
        UUID productId = UUID.randomUUID();
        commandGateway.sendAndWait(request.toCommand(productId, Instant.now(clock)));

        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/catalog/products/{id}")
                .buildAndExpand(productId)
                .toUri();
        return ResponseEntity.created(location).body(new ProductCommandResponse(productId));
    }

    @PutMapping("/{productId}")
    public ProductCommandResponse update(
            @PathVariable UUID productId,
            @Valid @RequestBody UpdateProductRequest request
    ) {
        commandGateway.sendAndWait(request.toCommand(productId, Instant.now(clock)));
        return new ProductCommandResponse(productId);
    }

    @PatchMapping("/{productId}/status")
    public ProductCommandResponse changeStatus(
            @PathVariable UUID productId,
            @Valid @RequestBody ChangeProductStatusRequest request
    ) {
        commandGateway.sendAndWait(new ChangeProductStatusCommand(
                productId, request.status(), Instant.now(clock)
        ));
        return new ProductCommandResponse(productId);
    }
}
