package com.ngogia.eshop.payment.repository;

import com.ngogia.eshop.payment.domain.Payment;
import com.ngogia.eshop.payment.domain.PaymentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID>, JpaSpecificationExecutor<Payment> {
    Optional<Payment> findByOrderId(UUID orderId);

    Optional<Payment> findOneByProviderTxnRef(String providerTxnRef);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Payment> findByProviderTxnRef(String providerTxnRef);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select p from Payment p where p.id = :id")
    Optional<Payment> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") UUID id);

    List<Payment> findTop50ByStatusAndUpdatedAtBeforeOrderByUpdatedAtAsc(PaymentStatus status, Instant cutoff);
}
