package com.fincore.fincore_platform.provider.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.Map;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class WebhookPayload {

    private String eventId;
    private String eventType;      // payment.completed, payment.failed, payment.reversed
    private OffsetDateTime timestamp;
    private Map<String, Object> data;

}
