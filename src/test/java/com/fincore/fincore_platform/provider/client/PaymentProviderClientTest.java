package com.fincore.fincore_platform.provider.client;

import com.fincore.fincore_platform.provider.dto.ProviderPaymentRequest;
import com.fincore.fincore_platform.provider.dto.ProviderPaymentResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;
import java.net.URI;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentProviderClientTest {

    @Mock private WebClient providerWebClient;
    @Mock private WebClient.RequestBodyUriSpec requestBodyUriSpec;
    @Mock private WebClient.RequestBodySpec requestBodySpec;
    @Mock private WebClient.RequestHeadersUriSpec requestHeadersUriSpec;
    @Mock private WebClient.RequestHeadersSpec requestHeadersSpec;
    @Mock
    private WebClient.ResponseSpec responseSpec;

    @InjectMocks
    private PaymentProviderClient paymentProviderClient;

    private ProviderPaymentRequest buildRequest() {
        return ProviderPaymentRequest.builder()
                .referenceId("pay-001")
                .amount(new BigDecimal("100.00"))
                .currency("USD")
                .paymentMethod("CARD")
                .idempotencyKey("idem-001")
                .build();
    }

    @BeforeEach
    void setUp() {
        paymentProviderClient = new PaymentProviderClient(providerWebClient);
    }

    @Test
    @DisplayName("should return COMPLETED when provider approves payment")
    void shouldReturnCompletedOnSuccess() {
        ProviderPaymentResponse expected = ProviderPaymentResponse.builder()
                .providerId("prov-001")
                .referenceId("pay-001")
                .status("COMPLETED")
                .amount(new BigDecimal("100.00"))
                .currency("USD")
                .message("Payment processed successfully")
                .build();

        // Mock the WebClient chain
        when(providerWebClient.post()).thenReturn(requestBodyUriSpec);
        when(requestBodyUriSpec.uri(anyString())).thenReturn(requestBodySpec);
        when(requestBodySpec.bodyValue(any(ProviderPaymentRequest.class)))
                .thenReturn(requestHeadersSpec);
        when(requestHeadersSpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.bodyToMono(ProviderPaymentResponse.class))
                .thenReturn(Mono.just(expected));

        ProviderPaymentResponse result = paymentProviderClient.processPayment(buildRequest());

        assertThat(result.getStatus()).isEqualTo("COMPLETED");
        assertThat(result.getReferenceId()).isEqualTo("pay-001");
        assertThat(result.getProviderId()).isEqualTo("prov-001");
        verify(providerWebClient).post();
    }

    @Test
    @DisplayName("should return FAILED with reason when provider declines")
    void shouldReturnFailedOnDecline() {
        ProviderPaymentResponse expected = ProviderPaymentResponse.builder()
                .referenceId("pay-001")
                .status("FAILED")
                .failureReason("CARD_DECLINED")
                .message("Payment failed: CARD_DECLINED")
                .build();

        when(providerWebClient.post()).thenReturn(requestBodyUriSpec);
        when(requestBodyUriSpec.uri(anyString())).thenReturn(requestBodySpec);
        when(requestBodySpec.bodyValue(any(ProviderPaymentRequest.class))).thenReturn(requestHeadersSpec);
        when(requestHeadersSpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.bodyToMono(ProviderPaymentResponse.class))
                .thenReturn(Mono.just(expected));

        ProviderPaymentResponse result = paymentProviderClient.processPayment(buildRequest());

        assertThat(result.getStatus()).isEqualTo("FAILED");
        assertThat(result.getFailureReason()).isEqualTo("CARD_DECLINED");
    }

    @Test
    @DisplayName("should return PROCESSING for async payments")
    void shouldReturnProcessingForAsyncPayment() {
        ProviderPaymentResponse expected = ProviderPaymentResponse.builder()
                .providerId("prov-002")
                .referenceId("pay-001")
                .status("PROCESSING")
                .message("Payment is being processed")
                .build();

        when(providerWebClient.post()).thenReturn(requestBodyUriSpec);
        when(requestBodyUriSpec.uri(anyString())).thenReturn(requestBodySpec);
        when(requestBodySpec.bodyValue(any(ProviderPaymentRequest.class))).thenReturn(requestHeadersSpec);
        when(requestHeadersSpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.bodyToMono(ProviderPaymentResponse.class))
                .thenReturn(Mono.just(expected));

        ProviderPaymentResponse result = paymentProviderClient.processPayment(buildRequest());

        assertThat(result.getStatus()).isEqualTo("PROCESSING");
        assertThat(result.getProviderId()).isEqualTo("prov-002");
    }

    @Test
    @DisplayName("should get payment status from provider")
    void shouldGetPaymentStatus() {
        ProviderPaymentResponse expected = ProviderPaymentResponse.builder()
                .providerId("prov-001")
                .referenceId("pay-001")
                .status("COMPLETED")
                .build();

        when(providerWebClient.get()).thenReturn(requestHeadersUriSpec);
        when(requestHeadersUriSpec.uri(anyString(), anyString())).thenReturn(requestHeadersSpec);
        when(requestHeadersSpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.bodyToMono(ProviderPaymentResponse.class))
                .thenReturn(Mono.just(expected));

        ProviderPaymentResponse result = paymentProviderClient.getPaymentStatus("prov-001");

        assertThat(result.getStatus()).isEqualTo("COMPLETED");
        verify(providerWebClient).get();
    }

    @Test
    @DisplayName("should throw exception when provider is unreachable")
    void shouldThrowWhenProviderUnreachable() {
        when(providerWebClient.post()).thenReturn(requestBodyUriSpec);
        when(requestBodyUriSpec.uri(anyString())).thenReturn(requestBodySpec);
        when(requestBodySpec.bodyValue(any(ProviderPaymentRequest.class))).thenReturn(requestHeadersSpec);
        when(requestHeadersSpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.bodyToMono(ProviderPaymentResponse.class))
                .thenReturn(Mono.error(new WebClientRequestException(
                        new RuntimeException("Connection refused"),
                        null, URI.create("http://localhost:9090"), HttpHeaders.EMPTY)));

        assertThatThrownBy(() -> paymentProviderClient.processPayment(buildRequest()))
                .isInstanceOf(WebClientRequestException.class);
    }
}
