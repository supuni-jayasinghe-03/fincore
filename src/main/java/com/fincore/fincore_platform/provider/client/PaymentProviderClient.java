package com.fincore.fincore_platform.provider.client;

import com.fincore.fincore_platform.common.metrics.PaymentMetrics;
import com.fincore.fincore_platform.provider.dto.ProviderPaymentRequest;
import com.fincore.fincore_platform.provider.dto.ProviderPaymentResponse;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import static com.fincore.fincore_platform.common.constant.RequestMappingConstant.PAYMENT_API;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentProviderClient {

    private final WebClient providerWebClient;
    private final PaymentMetrics paymentMetrics;

    @CircuitBreaker(name = "paymentProvider", fallbackMethod = "processPaymentFallback")
    @Retry(name = "paymentProvider")
    public ProviderPaymentResponse processPayment(ProviderPaymentRequest request) {
        log.info("Calling payment provider for reference: {}", request.getReferenceId());

        return paymentMetrics.getProviderCallTimer().record(() -> providerWebClient.post()
                .uri(PAYMENT_API)
                .bodyValue(request)
                .retrieve()
                .bodyToMono(ProviderPaymentResponse.class)
                .block());
    }

    @CircuitBreaker(name = "paymentProvider", fallbackMethod = "getPaymentStatusFallback")
    @Retry(name = "paymentProvider")
    public ProviderPaymentResponse getPaymentStatus(String providerId) {
        log.info("Checking payment status at provider: {}", providerId);

        return providerWebClient.get()
                .uri(PAYMENT_API + "/{id}", providerId)
                .retrieve()
                .bodyToMono(ProviderPaymentResponse.class)
                .block();
    }

    // Fallbacks when circuit is OPEN

    private ProviderPaymentResponse processPaymentFallback(ProviderPaymentRequest request, Throwable t) {
        log.error("Payment provider unavailable — circuit OPEN. Reference: {}, Error: {}",
                request.getReferenceId(), t.getMessage());

        return ProviderPaymentResponse.builder()
                .referenceId(request.getReferenceId())
                .status("FAILED")
                .failureReason("PROVIDER_UNAVAILABLE")
                .message("Payment provider is temporarily unavailable. Please try again later.")
                .build();
    }

    private ProviderPaymentResponse getPaymentStatusFallback(
            String providerId, Throwable t) {
        log.error("Cannot check payment status — circuit OPEN. ProviderId: {}, Error: {}",
                providerId, t.getMessage());

        return ProviderPaymentResponse.builder()
                .providerId(providerId)
                .status("UNKNOWN")
                .message("Payment provider is temporarily unavailable. Status check failed.")
                .build();
    }
}
