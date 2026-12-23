package com.innowise.paymentService.controller;

import com.innowise.paymentService.model.dto.request.CreatePaymentDto;
import com.innowise.paymentService.model.dto.response.ResponsePaymentDto;
import com.innowise.paymentService.model.dto.response.ResponsePaymentTotalDto;
import com.innowise.paymentService.model.enums.PaymentStatus;
import com.innowise.paymentService.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.Instant;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping
    public ResponseEntity<ResponsePaymentDto> createPayment(@Valid @RequestBody CreatePaymentDto dto, Authentication authentication) {
        ResponsePaymentDto payment = paymentService.createPayment(currentUserId(authentication), dto);
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri().path("/{id}").buildAndExpand(payment.id()).toUri();
        return ResponseEntity.created(location).body(payment);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ResponsePaymentDto> getPayment(@PathVariable String id) {
        return ResponseEntity.ok(paymentService.getPayment(id));
    }

    @GetMapping
    public ResponseEntity<Page<ResponsePaymentDto>> getPayments(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long orderId,
            @RequestParam(required = false) PaymentStatus status,
            @PageableDefault(size = 20, sort = "id") Pageable pageable
    ) {
        return ResponseEntity.ok(paymentService.getPayments(userId, orderId, status, pageable));
    }

    @GetMapping("/me")
    public ResponseEntity<Page<ResponsePaymentDto>> getMyPayments(
            @RequestParam(required = false) Long orderId,
            @RequestParam(required = false) PaymentStatus status,
            @PageableDefault(size = 20, sort = "id") Pageable pageable,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                paymentService.getPayments(currentUserId(authentication), orderId, status, pageable));
    }

    @GetMapping("/me/total")
    public ResponseEntity<ResponsePaymentTotalDto> getMyTotal(
            @RequestParam Instant from,
            @RequestParam Instant to,
            Authentication authentication
    ) {
        return ResponseEntity.ok(paymentService.getUserTotal(currentUserId(authentication), from, to));
    }

    @GetMapping("/total")
    public ResponseEntity<ResponsePaymentTotalDto> getTotalForAllUsers(
            @RequestParam Instant from,
            @RequestParam Instant to
    ) {
        return ResponseEntity.ok(paymentService.getTotalForAllUsers(from, to));
    }

    private Long currentUserId(Authentication authentication) {
        return Long.valueOf(authentication.getName());
    }
}
