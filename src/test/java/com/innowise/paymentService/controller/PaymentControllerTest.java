package com.innowise.paymentService.controller;

import com.innowise.paymentService.auth.config.JwtConfig;
import com.innowise.paymentService.auth.config.SecurityConfig;
import com.innowise.paymentService.auth.security.SecurityErrorHandler;
import com.innowise.paymentService.exception.PaymentNotFoundException;
import com.innowise.paymentService.exception.RandomNumberServiceUnavailableException;
import com.innowise.paymentService.model.dto.request.CreatePaymentDto;
import com.innowise.paymentService.model.dto.response.ResponsePaymentDto;
import com.innowise.paymentService.model.dto.response.ResponsePaymentTotalDto;
import com.innowise.paymentService.model.enums.PaymentStatus;
import com.innowise.paymentService.service.PaymentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PaymentController.class)
@Import({SecurityConfig.class, JwtConfig.class, SecurityErrorHandler.class})
@TestPropertySource(properties = "services.auth.url=http://localhost:0")
class PaymentControllerTest {

    private static final Instant NOW = Instant.parse("2026-12-13T12:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PaymentService paymentService;

    @Test
    void requestWithoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/payments/me"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(paymentService);
    }

    @Test
    void createPayment_usesUserIdFromToken() throws Exception {
        when(paymentService.createPayment(eq(7L), any(CreatePaymentDto.class))).thenReturn(
                new ResponsePaymentDto("payment-1", 3L, 7L, PaymentStatus.SUCCESS, NOW, new BigDecimal("49.99")));

        mockMvc.perform(post("/api/payments")
                        .with(jwt().jwt(token -> token.subject("7").claim("role", "USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId": 3, "paymentAmount": 49.99}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/payments/payment-1"))
                .andExpect(jsonPath("$.userId").value(7))
                .andExpect(jsonPath("$.status").value("SUCCESS"));

        verify(paymentService).createPayment(7L, new CreatePaymentDto(3L, new BigDecimal("49.99")));
    }

    @Test
    void createPayment_whenRandomNumberServiceIsDown_returns503() throws Exception {
        when(paymentService.createPayment(eq(7L), any(CreatePaymentDto.class)))
                .thenThrow(new RandomNumberServiceUnavailableException("timeout"));

        mockMvc.perform(post("/api/payments")
                        .with(jwt().jwt(token -> token.subject("7")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId": 3, "paymentAmount": 10}
                                """))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void createPayment_withInvalidBody_returns400() throws Exception {
        mockMvc.perform(post("/api/payments")
                        .with(jwt().jwt(token -> token.subject("7")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId": null, "paymentAmount": -5}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(2));
        verifyNoInteractions(paymentService);
    }

    @Test
    void getPayment_returnsPayment() throws Exception {
        when(paymentService.getPayment("payment-1")).thenReturn(
                new ResponsePaymentDto("payment-1", 3L, 7L, PaymentStatus.SUCCESS, NOW, new BigDecimal("49.99")));

        mockMvc.perform(get("/api/payments/payment-1")
                        .with(jwt().jwt(token -> token.subject("7"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("payment-1"));
    }

    @Test
    void getPayment_whenMissing_returns404() throws Exception {
        when(paymentService.getPayment("missing")).thenThrow(new PaymentNotFoundException("missing"));

        mockMvc.perform(get("/api/payments/missing")
                        .with(jwt().jwt(token -> token.subject("7"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void getPayments_passesFiltersToService() throws Exception {
        when(paymentService.getPayments(eq(7L), eq(3L), eq(PaymentStatus.SUCCESS), any()))
                .thenReturn(org.springframework.data.domain.Page.empty());

        mockMvc.perform(get("/api/payments")
                        .param("userId", "7")
                        .param("orderId", "3")
                        .param("status", "SUCCESS")
                        .with(jwt().jwt(token -> token.subject("7"))))
                .andExpect(status().isOk());

        verify(paymentService).getPayments(eq(7L), eq(3L), eq(PaymentStatus.SUCCESS), any());
    }

    @Test
    void getPayments_withUnknownStatus_returns400() throws Exception {
        mockMvc.perform(get("/api/payments")
                        .param("status", "WRONG")
                        .with(jwt().jwt(token -> token.subject("1"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getMyTotal_usesUserIdFromToken() throws Exception {
        Instant from = Instant.parse("2026-12-01T00:00:00Z");
        Instant to = Instant.parse("2026-12-31T23:59:59Z");
        when(paymentService.getUserTotal(7L, from, to))
                .thenReturn(new ResponsePaymentTotalDto(7L, from, to, new BigDecimal("150.00")));

        mockMvc.perform(get("/api/payments/me/total")
                        .param("from", from.toString())
                        .param("to", to.toString())
                        .with(jwt().jwt(token -> token.subject("7"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(150.00));
    }

    @Test
    void getTotal_withoutDates_returns400() throws Exception {
        mockMvc.perform(get("/api/payments/total")
                        .with(jwt().jwt(token -> token.subject("1").claim("role", "ADMIN"))))
                .andExpect(status().isBadRequest());
    }
}
