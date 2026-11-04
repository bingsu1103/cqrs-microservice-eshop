package com.ngogia.eshop.inventory.repository;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;

@Repository
public class InventoryIdempotencyLock {

    private final EntityManager entityManager;

    public InventoryIdempotencyLock(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public void acquire(String key) {
        entityManager.createNativeQuery(
                        "SELECT pg_advisory_xact_lock(hashtextextended(CAST(:lockKey AS text), 0))")
                .setParameter("lockKey", key)
                .getSingleResult();
    }
}
