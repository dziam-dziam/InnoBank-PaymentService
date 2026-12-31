package com.innowise.paymentService.service;

import com.innowise.paymentService.model.dto.request.CreatePaymentDto;
import com.innowise.paymentService.model.dto.response.ResponsePaymentDto;
import com.innowise.paymentService.model.dto.response.ResponsePaymentTotalDto;
import com.innowise.paymentService.model.enums.PaymentStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;

public interface PaymentService {

    ResponsePaymentDto createPayment(@NotNull @Positive Long userId, @NotNull @Valid CreatePaymentDto dto);

    ResponsePaymentDto getPayment(@NotNull String id);

    Page<ResponsePaymentDto> getPayments(
            @Positive Long userId,
            @Positive Long orderId,
            PaymentStatus status,
            @NotNull Pageable pageable
    );

    ResponsePaymentTotalDto getUserTotal(@NotNull @Positive Long userId, @NotNull Instant from, @NotNull Instant to);

    ResponsePaymentTotalDto getTotalForAllUsers(@NotNull Instant from, @NotNull Instant to);
}
