package com.ngogia.eshop.inventory.repository;

import com.ngogia.eshop.inventory.domain.StockLedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;
import java.util.UUID;

public interface StockLedgerRepository extends JpaRepository<StockLedgerEntry, UUID> {
    Optional<StockLedgerEntry> findByIdempotencyKey(String idempotencyKey);
    Page<StockLedgerEntry> findBySkuIdOrderByOccurredAtDesc(UUID skuId, Pageable pageable);
}
