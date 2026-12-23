package com.innowise.paymentService.kafka.event;

import com.innowise.paymentService.model.enums.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentEvent(
        PaymentEventType eventType,
        String paymentId,
        Long orderId,
        Long userId,
        PaymentStatus status,
        BigDecimal paymentAmount,
        Instant timestamp
) {
}
