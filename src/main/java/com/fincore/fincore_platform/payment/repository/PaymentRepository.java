package com.fincore.fincore_platform.payment.repository;

import com.fincore.fincore_platform.payment.entity.Payment;
import com.fincore.fincore_platform.payment.entity.PaymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByExternalId(UUID externalId);

    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    Page<Payment> findBySourceWalletExternalId(UUID walletExternalId, Pageable pageable);

    Page<Payment> findByStatus(PaymentStatus status, Pageable pageable);
}
