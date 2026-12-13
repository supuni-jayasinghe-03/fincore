package com.fincore.fincore_platform.customer.service;

import com.fincore.fincore_platform.common.exception.DuplicateResourceException;
import com.fincore.fincore_platform.common.exception.InvalidOperationException;
import com.fincore.fincore_platform.common.exception.ResourceNotFoundException;
import com.fincore.fincore_platform.customer.dto.CustomerRequest;
import com.fincore.fincore_platform.customer.dto.CustomerResponse;
import com.fincore.fincore_platform.customer.entity.Customer;
import com.fincore.fincore_platform.customer.entity.CustomerStatus;
import com.fincore.fincore_platform.customer.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerService {

    private final CustomerRepository customerRepository;

    @Transactional
    public CustomerResponse createCustomer(CustomerRequest request) {

        if (customerRepository.existsByEmail(request.getEmail())) {
            throw new DuplicateResourceException("Customer with email " + request.getEmail() + " already exists");
        }

        Customer customer = Customer.builder()
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .email(request.getEmail())
                .phone(request.getPhone())
                .build();

        Customer saved = customerRepository.save(customer);
        log.info("Created customer with externalId: {}", saved.getExternalId());

        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public CustomerResponse getCustomer(UUID externalId) {
        Customer customer = findByExternalId(externalId);
        return mapToResponse(customer);
    }

    @Transactional(readOnly = true)
    public Page<CustomerResponse> getAllCustomers(Pageable pageable) {
        return customerRepository.findAll(pageable)
                .map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    public Page<CustomerResponse> searchCustomers(String query, Pageable pageable) {
        return customerRepository
                .findByFirstNameContainingIgnoreCaseOrLastNameContainingIgnoreCase(
                        query, query, pageable)
                .map(this::mapToResponse);
    }

    @Transactional
    public CustomerResponse updateCustomerStatus(UUID externalId, CustomerStatus newStatus) {
        Customer customer = findByExternalId(externalId);

        validateStatusTransition(customer.getStatus(), newStatus);
        customer.setStatus(newStatus);
        Customer updated = customerRepository.save(customer);
        log.info("Updated customer {} status from {} to {}", externalId, customer.getStatus(), newStatus);

        return mapToResponse(updated);
    }

    private void validateStatusTransition(CustomerStatus current, CustomerStatus target) {
        // can't reactivate closed customer
        if (current == CustomerStatus.CLOSED) {
            throw new InvalidOperationException("Cannot change the status of closed customer");
        }
        // Can't close directly from SUSPENDED — must activate first
        if (current == CustomerStatus.SUSPENDED && target == CustomerStatus.CLOSED) {
            throw new InvalidOperationException(
                    "Cannot close a suspended customer. Activate first, then close.");
        }
    }

    public Customer findByExternalId(UUID externalId) {
        return customerRepository.findByExternalId(externalId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with id: " + externalId));
    }

    private CustomerResponse mapToResponse(Customer customer) {
        return CustomerResponse.builder()
                .id(customer.getExternalId())
                .firstName(customer.getFirstName())
                .lastName(customer.getLastName())
                .email(customer.getEmail())
                .phone(customer.getPhone())
                .status(customer.getStatus())
                .createdAt(customer.getCreatedAt())
                .updatedAt(customer.getUpdatedAt())
                .build();
    }
}
