package com.fincore.fincore_platform.common.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.Getter;
import org.springframework.stereotype.Component;

@Component
public class PaymentMetrics {

    private final Counter paymentsCreated;
    private final Counter paymentsCompleted;
    private final Counter paymentsFailed;
    private final Counter webhooksReceived;
    private final Counter webhooksInvalid;
    @Getter
    private final Timer providerCallTimer;

    public PaymentMetrics(MeterRegistry registry) {
        this.paymentsCreated = Counter.builder("fincore.payments.created")
                .description("Total payments created")
                .register(registry);

        this.paymentsCompleted = Counter.builder("fincore.payments.completed")
                .description("Total payments completed successfully")
                .register(registry);

        this.paymentsFailed = Counter.builder("fincore.payments.failed")
                .description("Total payments failed")
                .register(registry);

        this.webhooksReceived = Counter.builder("fincore.webhooks.received")
                .description("Total webhooks received from provider")
                .register(registry);

        this.webhooksInvalid = Counter.builder("fincore.webhooks.invalid")
                .description("Total webhooks with invalid signatures")
                .register(registry);

        this.providerCallTimer = Timer.builder("fincore.provider.call.duration")
                .description("Payment provider API call duration")
                .register(registry);
    }

    public void incrementPaymentsCreated() {
        paymentsCreated.increment();
    }
    public void incrementPaymentsCompleted() {
        paymentsCompleted.increment();
    }
    public void incrementPaymentsFailed() {
        paymentsFailed.increment();
    }
    public void incrementWebhooksReceived() {
        webhooksReceived.increment();
    }
    public void incrementWebhooksInvalid() {
        webhooksInvalid.increment();
    }

}
