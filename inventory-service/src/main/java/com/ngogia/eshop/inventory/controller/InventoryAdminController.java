package com.ngogia.eshop.inventory.controller;

import com.ngogia.eshop.inventory.dto.AdjustStockRequest;
import com.ngogia.eshop.inventory.dto.StockAdjustmentResponse;
import com.ngogia.eshop.inventory.dto.StockLedgerResponse;
import com.ngogia.eshop.inventory.dto.InventoryPageResponse;
import com.ngogia.eshop.inventory.dto.InventoryResponse;
import com.ngogia.eshop.inventory.dto.ReleaseReservationRequest;
import com.ngogia.eshop.inventory.dto.ReservationPageResponse;
import com.ngogia.eshop.inventory.dto.ReservationResponse;
import com.ngogia.eshop.inventory.domain.ReservationStatus;
import com.ngogia.eshop.inventory.service.InventoryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/inventory")
public class InventoryAdminController {

    private final InventoryService inventoryService;

    public InventoryAdminController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @PostMapping("/adjustments")
    @ResponseStatus(HttpStatus.CREATED)
    public StockAdjustmentResponse adjust(
            @Valid @RequestBody AdjustStockRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader(value = "X-Correlation-ID", required = false) String correlationId,
            Authentication authentication
    ) {
        return inventoryService.adjust(request.skuId(), request.delta(), request.reason(), idempotencyKey,
                RequestMetadataFactory.from(authentication, correlationId));
    }

    @GetMapping("/skus/{skuId}/ledger")
    public java.util.List<StockLedgerResponse> ledger(
            @PathVariable java.util.UUID skuId,
            @RequestParam(defaultValue = "50") int size
    ) {
        return inventoryService.ledger(skuId, size);
    }

    @GetMapping("/skus")
    public InventoryPageResponse inventory(
            @RequestParam(required = false) java.util.UUID skuId,
            @RequestParam(defaultValue = "false") boolean lowStock,
            @RequestParam(defaultValue = "10") long threshold,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return inventoryService.listInventory(skuId, lowStock, threshold, page, size);
    }

    @GetMapping("/skus/batch")
    public List<InventoryResponse> inventoryBatch(
            @RequestParam List<UUID> skuIds
    ) {
        return inventoryService.inventoryBatch(skuIds);
    }

    @GetMapping("/reservations")
    public ReservationPageResponse reservations(
            @RequestParam(required = false) ReservationStatus status,
            @RequestParam(required = false) java.util.UUID orderId,
            @RequestParam(required = false) java.util.UUID skuId,
            @RequestParam(required = false) java.time.Instant expiresBefore,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return inventoryService.listReservations(status, orderId, skuId, expiresBefore, page, size);
    }

    @PostMapping("/reservations/{orderId}/{skuId}/release")
    public ReservationResponse releaseReservation(
            @PathVariable java.util.UUID orderId,
            @PathVariable java.util.UUID skuId,
            @Valid @RequestBody ReleaseReservationRequest request,
            @RequestHeader(value = "X-Correlation-ID", required = false) String correlationId,
            Authentication authentication
    ) {
        return inventoryService.release(orderId, skuId, request.reason(),
                RequestMetadataFactory.from(authentication, correlationId));
    }
}
