package com.fincore.fincore_platform.cutomer.service;

import com.fincore.fincore_platform.common.exception.DuplicateResourceException;
import com.fincore.fincore_platform.common.exception.InvalidOperationException;
import com.fincore.fincore_platform.common.exception.ResourceNotFoundException;
import com.fincore.fincore_platform.customer.dto.CustomerRequest;
import com.fincore.fincore_platform.customer.dto.CustomerResponse;
import com.fincore.fincore_platform.customer.entity.Customer;
import com.fincore.fincore_platform.customer.entity.CustomerStatus;
import com.fincore.fincore_platform.customer.repository.CustomerRepository;
import com.fincore.fincore_platform.customer.service.CustomerService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    @InjectMocks
    private CustomerService customerService;

    @Nested
    @DisplayName("createCustomer")
    class CreateCustomer {

        @Test
        @DisplayName("should create customer successfully")
        void shouldCreateCustomer() {
            CustomerRequest request = CustomerRequest.builder()
                    .firstName("John")
                    .lastName("Doe")
                    .email("john@example.com")
                    .phone("+94123456789")
                    .build();

            UUID externalId = UUID.randomUUID();
            Customer savedCustomer = Customer.builder()
                    .id(1L)
                    .externalId(externalId)
                    .firstName("John")
                    .lastName("Doe")
                    .email("john@example.com")
                    .phone("+94123456789")
                    .status(CustomerStatus.ACTIVE)
                    .createdAt(OffsetDateTime.now())
                    .updatedAt(OffsetDateTime.now())
                    .build();

            when(customerRepository.existsByEmail("john@example.com")).thenReturn(false);
            when(customerRepository.save(any(Customer.class))).thenReturn(savedCustomer);

            CustomerResponse response = customerService.createCustomer(request);

            assertThat(response.getId()).isEqualTo(externalId);
            assertThat(response.getFirstName()).isEqualTo("John");
            assertThat(response.getEmail()).isEqualTo("john@example.com");
            assertThat(response.getStatus()).isEqualTo(CustomerStatus.ACTIVE);

            verify(customerRepository).existsByEmail("john@example.com");
            verify(customerRepository).save(any(Customer.class));

        }

        @Test
        @DisplayName("should throw DuplicateResourceException when email already exists")
        void shouldThrowOnDuplicateEmail() {
            CustomerRequest request = CustomerRequest.builder()
                    .firstName("John")
                    .lastName("Doe")
                    .email("existing@example.com")
                    .build();

            when(customerRepository.existsByEmail("existing@example.com")).thenReturn(true);

            assertThatThrownBy(() -> customerService.createCustomer(request))
                    .isInstanceOf(DuplicateResourceException.class)
                    .hasMessageContaining("existing@example.com");

            verify(customerRepository, never()).save(any());
        }

    }

    @Nested
    @DisplayName("updateCustomerStatus")
    class UpdateStatus {

        @Test
        @DisplayName("should suspend an active customer")
        void shouldSuspendActiveCustomer() {
            UUID externalId = UUID.randomUUID();
            Customer customer = Customer.builder()
                    .id(1L)
                    .externalId(externalId)
                    .firstName("Test")
                    .lastName("User")
                    .email("test@example.com")
                    .status(CustomerStatus.ACTIVE)
                    .createdAt(OffsetDateTime.now())
                    .updatedAt(OffsetDateTime.now())
                    .build();

            when(customerRepository.findByExternalId(externalId)).thenReturn(Optional.of(customer));
            when(customerRepository.save(any(Customer.class))).thenReturn(customer);

            CustomerResponse response = customerService.updateCustomerStatus(
                    externalId, CustomerStatus.SUSPENDED);

            assertThat(response.getStatus()).isEqualTo(CustomerStatus.SUSPENDED);
        }

        @Test
        @DisplayName("should reject status change on closed customer")
        void shouldRejectClosedCustomerStatusChange() {
            UUID externalId = UUID.randomUUID();
            Customer customer = Customer.builder()
                    .id(1L)
                    .externalId(externalId)
                    .status(CustomerStatus.CLOSED)
                    .createdAt(OffsetDateTime.now())
                    .updatedAt(OffsetDateTime.now())
                    .build();

            when(customerRepository.findByExternalId(externalId)).thenReturn(Optional.of(customer));

            assertThatThrownBy(() ->
                    customerService.updateCustomerStatus(externalId, CustomerStatus.ACTIVE))
                    .isInstanceOf(InvalidOperationException.class)
                    .hasMessageContaining("closed");
        }

        @Test
        @DisplayName("should throw ResourceNotFoundException for unknown customer")
        void shouldThrowOnUnknownCustomer() {
            UUID unknownId = UUID.randomUUID();
            when(customerRepository.findByExternalId(unknownId)).thenReturn(Optional.empty());

            assertThatThrownBy(() ->
                    customerService.updateCustomerStatus(unknownId, CustomerStatus.SUSPENDED))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }

}
