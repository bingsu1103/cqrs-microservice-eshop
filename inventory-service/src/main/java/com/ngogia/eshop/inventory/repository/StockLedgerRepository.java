package com.ngogia.eshop.inventory.repository;

import com.ngogia.eshop.inventory.domain.StockLedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface StockLedgerRepository extends JpaRepository<StockLedgerEntry, UUID> {
    Optional<StockLedgerEntry> findByIdempotencyKey(String idempotencyKey);
}
