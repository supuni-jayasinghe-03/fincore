package com.fincore.fincore_platform.account.repository;

import com.fincore.fincore_platform.account.entity.Account;
import com.fincore.fincore_platform.account.entity.AccountStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AccountRepository extends JpaRepository<Account, Long> {

    Optional<Account> findByExternalId(UUID externalId);

    Optional<Account> findByAccountNumber(String accountNumber);

    @Query("SELECT a FROM Account a JOIN FETCH a.customer WHERE a.externalId = :externalId")
    Optional<Account> findByExternalIdWithCustomer(@Param("externalId") UUID externalId);

    List<Account> findByCustomerId(Long customerId);

    Page<Account> findByCustomerExternalId(UUID customerExternalId, Pageable pageable);

    Page<Account> findByStatus(AccountStatus status, Pageable pageable);

}
