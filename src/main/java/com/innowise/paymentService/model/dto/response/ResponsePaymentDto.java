package com.innowise.paymentService.model.dto.response;

import com.innowise.paymentService.model.enums.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record ResponsePaymentDto(
        String id,
        Long orderId,
        Long userId,
        PaymentStatus status,
        Instant timestamp,
        BigDecimal paymentAmount
) {
}
