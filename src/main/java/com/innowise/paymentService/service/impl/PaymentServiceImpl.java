package com.innowise.paymentService.service.impl;

import com.innowise.paymentService.client.RandomNumberClient;
import com.innowise.paymentService.mapper.PaymentMapper;
import com.innowise.paymentService.model.dto.request.CreatePaymentDto;
import com.innowise.paymentService.model.dto.response.ResponsePaymentDto;
import com.innowise.paymentService.model.dto.response.ResponsePaymentTotalDto;
import com.innowise.paymentService.model.entity.Payment;
import com.innowise.paymentService.model.enums.PaymentStatus;
import com.innowise.paymentService.repository.PaymentRepository;
import com.innowise.paymentService.service.PaymentService;
import com.innowise.paymentService.specification.PaymentSpecifications;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;

@Service
@Validated
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PaymentServiceImpl implements PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentMapper paymentMapper;
    private final RandomNumberClient randomNumberClient;
    private final Clock clock;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    @PreAuthorize("#userId.toString() == authentication.name")
    public ResponsePaymentDto createPayment(Long userId, CreatePaymentDto dto) {
        Payment payment = paymentMapper.toEntity(dto, userId);
        payment.setStatus(resolveStatus(randomNumberClient.getRandomNumber()));
        payment.setTimestamp(Instant.now(clock));

        Payment savedPayment = paymentRepository.save(payment);
        eventPublisher.publishEvent(paymentMapper.toCreatePaymentEvent(savedPayment));

        return paymentMapper.toDto(savedPayment);
    }

    @Override
    @PreAuthorize("hasRole('ADMIN') or (#userId != null and #userId.toString() == authentication.name)")
    public Page<ResponsePaymentDto> getPayments(Long userId, Long orderId, PaymentStatus status, Pageable pageable) {
        return paymentRepository.findAll(PaymentSpecifications.filter(userId, orderId, status), pageable)
                .map(paymentMapper::toDto);
    }

    @Override
    @PreAuthorize("#userId.toString() == authentication.name")
    public ResponsePaymentTotalDto getUserTotal(Long userId, Instant from, Instant to) {
        validateRange(from, to);
        BigDecimal total = paymentRepository.sumByUserIdAndTimestampBetween(userId, from, to);
        return new ResponsePaymentTotalDto(userId, from, to, total);
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    public ResponsePaymentTotalDto getTotalForAllUsers(Instant from, Instant to) {
        validateRange(from, to);
        BigDecimal total = paymentRepository.sumByTimestampBetween(from, to);
        return new ResponsePaymentTotalDto(null, from, to, total);
    }

    private PaymentStatus resolveStatus(long randomNumber) {
        return randomNumber % 2 == 0 ? PaymentStatus.SUCCESS : PaymentStatus.FAILED;
    }

    private void validateRange(Instant from, Instant to) {
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("'from' must be before or equal to 'to'");
        }
    }
}
