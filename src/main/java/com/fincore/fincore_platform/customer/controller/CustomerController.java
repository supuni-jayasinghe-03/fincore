package com.fincore.fincore_platform.customer.controller;

import com.fincore.fincore_platform.common.constant.RequestMappingConstant;
import com.fincore.fincore_platform.common.response.ApiResponse;
import com.fincore.fincore_platform.customer.dto.CustomerRequest;
import com.fincore.fincore_platform.customer.dto.CustomerResponse;
import com.fincore.fincore_platform.customer.entity.CustomerStatus;
import com.fincore.fincore_platform.customer.service.CustomerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping(RequestMappingConstant.CUSTOMERS_API)
@RequiredArgsConstructor
@Tag(name = "Customers", description = "Customer registration and management")
public class CustomerController {

    private final CustomerService customerService;

    @Operation(summary = "Register a new customer",
            description = "Creates a customer with ACTIVE status. Email must be unique.")
    @PostMapping
    public ResponseEntity<ApiResponse<CustomerResponse>> createCustomer(@Valid @RequestBody CustomerRequest request) {
        CustomerResponse response = customerService.createCustomer(request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Customer created successfully"));
    }

    @Operation(summary = "Get customer by ID")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<CustomerResponse>> getCustomer(@PathVariable UUID id) {
        CustomerResponse response = customerService.getCustomer(id);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @Operation(summary = "List all customers", description = "Paginated, sorted by creation date descending")
    @GetMapping
    public ResponseEntity<ApiResponse<Page<CustomerResponse>>> getAllCustomers(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        Page<CustomerResponse> response = customerService.getAllCustomers(pageable);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @Operation(summary = "Search customers by name")
    @GetMapping("/search")
    public ResponseEntity<ApiResponse<Page<CustomerResponse>>> searchCustomers(
            @RequestParam String query,
            @PageableDefault(size = 20) Pageable pageable) {
        Page<CustomerResponse> response = customerService.searchCustomers(query, pageable);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @Operation(summary = "Update customer status",
            description = "CLOSED is terminal. Cannot close from SUSPENDED — activate first.")
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<CustomerResponse>> updateStatus(@PathVariable UUID id,
                                                                      @RequestParam CustomerStatus status) {
        CustomerResponse response = customerService.updateCustomerStatus(id, status);
        return ResponseEntity.ok(ApiResponse.success(response, "Status updated successfully"));
    }
}
