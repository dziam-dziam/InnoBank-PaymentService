package com.innowise.paymentService.model.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record CreatePaymentDto(
        @NotNull(message = "Order id cannot be null")
        @Positive(message = "Order id must be positive")
        Long orderId,

        @NotNull(message = "Payment amount cannot be null")
        @DecimalMin(value = "0.01", message = "Payment amount must be greater than 0")
        @Digits(integer = 17, fraction = 2, message = "Payment amount can have at most 2 decimal places")
        BigDecimal paymentAmount
) {
}
