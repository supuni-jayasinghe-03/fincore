package com.fincore.fincore_platform.payment.controller;

import com.fincore.fincore_platform.common.response.ApiResponse;
import com.fincore.fincore_platform.payment.dto.PaymentRequest;
import com.fincore.fincore_platform.payment.dto.PaymentResponse;
import com.fincore.fincore_platform.payment.entity.PaymentStatus;
import com.fincore.fincore_platform.payment.service.PaymentService;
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

import static com.fincore.fincore_platform.common.constant.RequestMappingConstant.PAYMENT_API;

@RestController
@RequestMapping(PAYMENT_API)
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping
    public ResponseEntity<ApiResponse<PaymentResponse>> processPayment(
            @Valid @RequestBody PaymentRequest request) {
        PaymentResponse response = paymentService.processPayment(request);

        // Return 200 for idempotency replays, 201 for new payments
        HttpStatus status = response.getStatus() == PaymentStatus.COMPLETED ||
                response.getStatus() == PaymentStatus.FAILED ? HttpStatus.OK : HttpStatus.CREATED;

        return ResponseEntity.status(status).body(ApiResponse.success(response));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PaymentResponse>> getPayment(@PathVariable UUID id) {
        PaymentResponse response = paymentService.getPayment(id);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/by-key/{idempotencyKey}")
    public ResponseEntity<ApiResponse<PaymentResponse>> getByIdempotencyKey(
            @PathVariable String idempotencyKey) {
        PaymentResponse response = paymentService.getPaymentByIdempotencyKey(idempotencyKey);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/wallet/{walletId}")
    public ResponseEntity<ApiResponse<Page<PaymentResponse>>> getPaymentsByWallet(
            @PathVariable UUID walletId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        Page<PaymentResponse> response = paymentService.getPaymentsByWallet(walletId, pageable);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
