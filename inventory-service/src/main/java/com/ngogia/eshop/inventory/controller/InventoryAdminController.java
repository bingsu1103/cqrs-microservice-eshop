package com.ngogia.eshop.inventory.controller;

import com.ngogia.eshop.inventory.dto.AdjustStockRequest;
import com.ngogia.eshop.inventory.dto.StockAdjustmentResponse;
import com.ngogia.eshop.inventory.dto.StockLedgerResponse;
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
}
