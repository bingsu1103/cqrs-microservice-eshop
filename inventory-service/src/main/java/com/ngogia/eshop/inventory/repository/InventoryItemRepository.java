package com.ngogia.eshop.inventory.repository;

import com.ngogia.eshop.inventory.domain.InventoryItem;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface InventoryItemRepository extends JpaRepository<InventoryItem, UUID>, JpaSpecificationExecutor<InventoryItem> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select item from InventoryItem item where item.skuId = :skuId")
    Optional<InventoryItem> findByIdForUpdate(@Param("skuId") UUID skuId);

    @Modifying
    @Query(value = """
            INSERT INTO inventory_items (sku_id, on_hand, reserved, version, created_at, updated_at)
            VALUES (:skuId, 0, 0, 0, :now, :now)
            ON CONFLICT (sku_id) DO NOTHING
            """, nativeQuery = true)
    int ensureExists(@Param("skuId") UUID skuId, @Param("now") java.time.Instant now);
}
