package com.fincore.fincore_platform.ledger.repository;

import com.fincore.fincore_platform.ledger.entity.LedgerEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface LedgerRepository extends JpaRepository<LedgerEntry, Long> {

    Page<LedgerEntry> findByWalletExternalId(UUID walletExternalId, Pageable pageable);

    List<LedgerEntry> findByTransactionId(UUID transactionId);

    @Query("SELECT le FROM LedgerEntry le WHERE le.wallet.externalId = :walletId " +
            "ORDER BY le.createdAt DESC")
    Page<LedgerEntry> findByWalletIdOrderByCreatedAtDesc(
            @Param("walletId") UUID walletId, Pageable pageable);
}
