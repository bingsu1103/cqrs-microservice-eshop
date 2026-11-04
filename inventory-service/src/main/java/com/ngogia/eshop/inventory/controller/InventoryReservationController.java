package com.ngogia.eshop.inventory.controller;

import com.ngogia.eshop.inventory.dto.ReleaseReservationRequest;
import com.ngogia.eshop.inventory.dto.ReservationResponse;
import com.ngogia.eshop.inventory.dto.ReserveStockRequest;
import com.ngogia.eshop.inventory.service.InventoryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/inventory/reservations")
public class InventoryReservationController {

    private final InventoryService inventoryService;

    public InventoryReservationController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationResponse reserve(
            @Valid @RequestBody ReserveStockRequest request,
            @RequestHeader(value = "X-Correlation-ID", required = false) String correlationId,
            Authentication authentication
    ) {
        return inventoryService.reserve(request.orderId(), request.skuId(), request.quantity(),
                RequestMetadataFactory.from(authentication, correlationId));
    }

    @PostMapping("/{orderId}/{skuId}/release")
    public ReservationResponse release(
            @PathVariable UUID orderId,
            @PathVariable UUID skuId,
            @Valid @RequestBody(required = false) ReleaseReservationRequest request,
            @RequestHeader(value = "X-Correlation-ID", required = false) String correlationId,
            Authentication authentication
    ) {
        return inventoryService.release(orderId, skuId, request == null ? null : request.reason(),
                RequestMetadataFactory.from(authentication, correlationId));
    }

    @PostMapping("/{orderId}/{skuId}/confirm")
    public ReservationResponse confirm(
            @PathVariable UUID orderId,
            @PathVariable UUID skuId,
            @RequestHeader(value = "X-Correlation-ID", required = false) String correlationId,
            Authentication authentication
    ) {
        return inventoryService.confirm(orderId, skuId,
                RequestMetadataFactory.from(authentication, correlationId));
    }

    @GetMapping("/{orderId}/{skuId}")
    public ReservationResponse get(@PathVariable UUID orderId, @PathVariable UUID skuId) {
        return inventoryService.getReservation(orderId, skuId);
    }
}
