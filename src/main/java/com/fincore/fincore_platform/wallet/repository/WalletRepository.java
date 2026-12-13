package com.fincore.fincore_platform.wallet.repository;

import com.fincore.fincore_platform.wallet.entity.Wallet;
import com.fincore.fincore_platform.wallet.entity.WalletStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface WalletRepository extends JpaRepository<Wallet, Long> {

    Optional<Wallet> findByExternalId(UUID externalId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM Wallet w WHERE w.externalId = :externalId")
    Optional<Wallet> findByExternalIdForUpdate(@Param("externalId") UUID externalId);

    @Query("SELECT w FROM Wallet w JOIN FETCH w.account WHERE w.externalId = :externalId")
    Optional<Wallet> findByExternalIdWithAccount(@Param("externalId") UUID externalId);

    Page<Wallet> findByAccountExternalId(UUID accountExternalId, Pageable pageable);

    boolean existsByAccountIdAndCurrency(Long accountId, String currency);

    Page<Wallet> findByStatus(WalletStatus status, Pageable pageable);
}
