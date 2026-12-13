package com.fincore.fincore_platform.account.controller;

import com.fincore.fincore_platform.account.dto.AccountRequest;
import com.fincore.fincore_platform.account.dto.AccountResponse;
import com.fincore.fincore_platform.account.entity.AccountStatus;
import com.fincore.fincore_platform.account.service.AccountService;
import com.fincore.fincore_platform.common.constant.RequestMappingConstant;
import com.fincore.fincore_platform.common.response.ApiResponse;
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
@RequestMapping(RequestMappingConstant.ACCOUNTS_API)
@RequiredArgsConstructor
@Tag(name = "Accounts", description = "Account management linked to customers")
public class AccountController {

    private final AccountService accountService;

    @Operation(summary = "Create a new account",
            description = "Creates an account for ACTIVE customer.")
    @PostMapping
    public ResponseEntity<ApiResponse<AccountResponse>> createAccount(@Valid @RequestBody AccountRequest request) {
        AccountResponse response = accountService.createAccount(request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Account created successfully"));
    }

    @Operation(summary = "Get account by ID")
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AccountResponse>> getAccount(@PathVariable UUID id) {
        AccountResponse response = accountService.getAccount(id);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @Operation(summary = "List all accounts", description = "Paginated, sorted by creation date descending")
    @GetMapping
    public ResponseEntity<ApiResponse<Page<AccountResponse>>> getAllAccounts(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        Page<AccountResponse> response = accountService.getAllAccounts(pageable);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @Operation(summary = "List all account for a given customer")
    @GetMapping("/customer/{customerId}")
    public ResponseEntity<ApiResponse<Page<AccountResponse>>> getAccountsByCustomer(@PathVariable UUID customerId,
                                                                                    @PageableDefault(size = 20) Pageable pageable) {
        Page<AccountResponse> response = accountService.getAccountsByCustomer(customerId, pageable);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @Operation(summary = "Update account status")
    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<AccountResponse>> updateStatus(@PathVariable UUID id,
                                                                     @RequestParam AccountStatus status) {
        AccountResponse response = accountService.updateAccountStatus(id, status);
        return ResponseEntity.ok(ApiResponse.success(response, "Account status updated"));
    }
}
