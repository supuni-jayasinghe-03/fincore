package com.fincore.fincore_platform.account.service;

import com.fincore.fincore_platform.account.dto.AccountRequest;
import com.fincore.fincore_platform.account.dto.AccountResponse;
import com.fincore.fincore_platform.account.entity.Account;
import com.fincore.fincore_platform.account.entity.AccountStatus;
import com.fincore.fincore_platform.account.repository.AccountRepository;
import com.fincore.fincore_platform.common.exception.InvalidOperationException;
import com.fincore.fincore_platform.common.exception.ResourceNotFoundException;
import com.fincore.fincore_platform.customer.entity.Customer;
import com.fincore.fincore_platform.customer.entity.CustomerStatus;
import com.fincore.fincore_platform.customer.service.CustomerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Slf4j
@Service
@RequiredArgsConstructor
public class AccountService {

    private final AccountRepository accountRepository;
    private final CustomerService customerService;

    @Transactional
    public AccountResponse createAccount(AccountRequest request) {
        Customer customer = customerService.findByExternalId(request.getCustomerId());

        // Only active customers can open new accounts
        if (customer.getStatus() != CustomerStatus.ACTIVE) {
            throw new InvalidOperationException(
                    "Cannot create account for a " + customer.getStatus() + " customer");
        }

        Account account = Account.builder()
                .customer(customer)
                .accountNumber(generateAccountNumber())
                .accountType(request.getAccountType())
                .build();

        Account saved = accountRepository.save(account);
        log.info("Created account {} for customer {}",
                saved.getExternalId(), customer.getExternalId());

        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccount(UUID externalId) {
        Account account = findByExternalId(externalId);
        return mapToResponse(account);
    }

    public Page<AccountResponse> getAccountsByCustomer(UUID customerExternalId, Pageable pageable) {
        return accountRepository.findByCustomerExternalId(customerExternalId, pageable)
                .map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    public Page<AccountResponse> getAllAccounts(Pageable pageable) {
        return accountRepository.findAll(pageable)
                .map(this::mapToResponse);
    }

    @Transactional
    public AccountResponse updateAccountStatus(UUID externalId, AccountStatus newStatus) {
        Account account = findByExternalId(externalId);

        validateStatusTransition(account.getStatus(), newStatus);

        account.setStatus(newStatus);
        Account updated = accountRepository.save(account);
        log.info("Updated account {} status to {}", externalId, newStatus);

        return mapToResponse(updated);
    }


    public Account findByExternalId(UUID externalId) {
        return accountRepository.findByExternalId(externalId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with id: " + externalId));
    }

    private void validateStatusTransition(AccountStatus current, AccountStatus target) {
        if (current == AccountStatus.CLOSED) {
            throw new InvalidOperationException("Cannot change status of a closed account");
        }
        if (current == AccountStatus.SUSPENDED && target == AccountStatus.CLOSED) {
            throw new InvalidOperationException(
                    "Cannot close a suspended account. Activate first, then close.");
        }
    }

    private String generateAccountNumber() {
        long number = ThreadLocalRandom.current().nextLong(1_000_000_000L, 9_999_999_999L);
        return "FIN" + number;
    }

    private AccountResponse mapToResponse(Account account) {
        return AccountResponse.builder()
                .id(account.getExternalId())
                .customerId(account.getCustomer().getExternalId())
                .accountNumber(account.getAccountNumber())
                .accountType(account.getAccountType())
                .status(account.getStatus())
                .createdAt(account.getCreatedAt())
                .updatedAt(account.getUpdatedAt())
                .build();
    }

}
