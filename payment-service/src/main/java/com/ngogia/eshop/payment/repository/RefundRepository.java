package com.ngogia.eshop.payment.repository;

import com.ngogia.eshop.payment.domain.Refund;
import com.ngogia.eshop.payment.domain.RefundStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefundRepository extends JpaRepository<Refund, UUID> {
    Optional<Refund> findByIdempotencyKey(String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Refund r where r.id = :id")
    Optional<Refund> findByIdForUpdate(@Param("id") UUID id);

    @Query("select coalesce(sum(r.amount), 0) from Refund r where r.paymentId = :paymentId and r.status in :statuses")
    long sumAmountByPaymentIdAndStatuses(@Param("paymentId") UUID paymentId,
                                         @Param("statuses") Collection<RefundStatus> statuses);

    List<Refund> findTop50ByStatusAndUpdatedAtBeforeOrderByUpdatedAtAsc(RefundStatus status, Instant cutoff);
    List<Refund> findByPaymentIdOrderByCreatedAtDesc(UUID paymentId);
}
