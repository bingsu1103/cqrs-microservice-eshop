package com.ngogia.eshop.inventory.controller;

import com.ngogia.eshop.inventory.dto.InventoryResponse;
import com.ngogia.eshop.inventory.service.InventoryService;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/v1/inventory/skus")
public class InventoryQueryController {

    private final InventoryService inventoryService;

    public InventoryQueryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping("/{skuId}/availability")
    public ResponseEntity<InventoryResponse> availability(@PathVariable UUID skuId) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(5, TimeUnit.SECONDS).cachePublic())
                .body(inventoryService.availability(skuId));
    }
}
