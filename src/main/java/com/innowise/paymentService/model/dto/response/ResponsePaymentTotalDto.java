package com.innowise.paymentService.model.dto.response;

import java.math.BigDecimal;
import java.time.Instant;

public record ResponsePaymentTotalDto(
        Long userId,
        Instant from,
        Instant to,
        BigDecimal total
) {
}
