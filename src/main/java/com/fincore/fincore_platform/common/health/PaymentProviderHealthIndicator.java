package com.fincore.fincore_platform.common.health;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentProviderHealthIndicator implements HealthIndicator {

    private final WebClient webClient;

    @Override
    public @Nullable Health health() {
        try {
            webClient.get()
                    .uri("/health")
                    .retrieve()
                    .bodyToMono(String.class)
                    .block(Duration.ofSeconds(3));

            return Health.up()
                    .withDetail("provider", "Payment Provider Simulator")
                    .withDetail("status", "reachable")
                    .build();
        } catch (Exception e) {
            log.warn("Payment provider health check failed: {}", e.getMessage());
            return Health.down()
                    .withDetail("provider", "Payment Provider Simulator")
                    .withDetail("error", e.getMessage())
                    .build();
        }
    }
}
