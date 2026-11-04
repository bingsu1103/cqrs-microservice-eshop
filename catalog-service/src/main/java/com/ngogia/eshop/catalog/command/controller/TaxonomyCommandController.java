package com.ngogia.eshop.catalog.command.controller;

import com.ngogia.eshop.catalog.command.command.ChangeTaxonomyStatusCommand;
import com.ngogia.eshop.catalog.command.command.CreateTaxonomyCommand;
import com.ngogia.eshop.catalog.command.command.UpdateTaxonomyCommand;
import com.ngogia.eshop.catalog.command.model.ChangeProductStatusRequest;
import com.ngogia.eshop.catalog.command.model.CreateTaxonomyRequest;
import com.ngogia.eshop.catalog.command.model.ProductCommandResponse;
import com.ngogia.eshop.catalog.command.model.UpdateTaxonomyRequest;
import com.ngogia.eshop.catalog.shared.model.TaxonomyType;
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

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
public class TaxonomyCommandController {

    private final CommandGateway commandGateway;
    private final Clock clock;

    public TaxonomyCommandController(CommandGateway commandGateway, Clock clock) {
        this.commandGateway = commandGateway;
        this.clock = clock;
    }

    @PostMapping("/brands")
    ResponseEntity<ProductCommandResponse> createBrand(@Valid @RequestBody CreateTaxonomyRequest request) {
        return create(request, TaxonomyType.BRAND, "brands");
    }

    @PostMapping("/categories")
    ResponseEntity<ProductCommandResponse> createCategory(@Valid @RequestBody CreateTaxonomyRequest request) {
        return create(request, TaxonomyType.CATEGORY, "categories");
    }

    @PutMapping("/brands/{id}")
    ProductCommandResponse updateBrand(@PathVariable UUID id, @Valid @RequestBody UpdateTaxonomyRequest request) {
        return update(id, request, TaxonomyType.BRAND);
    }

    @PutMapping("/categories/{id}")
    ProductCommandResponse updateCategory(@PathVariable UUID id, @Valid @RequestBody UpdateTaxonomyRequest request) {
        return update(id, request, TaxonomyType.CATEGORY);
    }

    @PatchMapping("/brands/{id}/status")
    ProductCommandResponse changeBrandStatus(
            @PathVariable UUID id, @Valid @RequestBody ChangeProductStatusRequest request
    ) {
        return changeStatus(id, request, TaxonomyType.BRAND);
    }

    @PatchMapping("/categories/{id}/status")
    ProductCommandResponse changeCategoryStatus(
            @PathVariable UUID id, @Valid @RequestBody ChangeProductStatusRequest request
    ) {
        return changeStatus(id, request, TaxonomyType.CATEGORY);
    }

    private ResponseEntity<ProductCommandResponse> create(
            CreateTaxonomyRequest request, TaxonomyType type, String path
    ) {
        UUID id = UUID.randomUUID();
        commandGateway.sendAndWait(new CreateTaxonomyCommand(
                id, type, request.name(), request.slug(), Instant.now(clock)
        ));
        var location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/catalog/" + path + "/{slug}")
                .buildAndExpand(request.slug()).toUri();
        return ResponseEntity.created(location).body(new ProductCommandResponse(id));
    }

    private ProductCommandResponse update(UUID id, UpdateTaxonomyRequest request, TaxonomyType type) {
        commandGateway.sendAndWait(new UpdateTaxonomyCommand(id, type, request.name(), Instant.now(clock)));
        return new ProductCommandResponse(id);
    }

    private ProductCommandResponse changeStatus(
            UUID id, ChangeProductStatusRequest request, TaxonomyType type
    ) {
        commandGateway.sendAndWait(new ChangeTaxonomyStatusCommand(
                id, type, request.status(), Instant.now(clock)
        ));
        return new ProductCommandResponse(id);
    }
}
