package com.innowise.paymentService.integration;

import com.innowise.paymentService.model.entity.Payment;
import com.innowise.paymentService.model.enums.PaymentStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import java.math.BigDecimal;
import java.time.Instant;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GetPaymentsIT extends AbstractIntegrationTest {

    private static final String FROM = "2026-12-01T00:00:00Z";
    private static final String TO = "2026-12-31T23:59:59Z";

    @BeforeEach
    void savePayments() {
        save(7L, 1L, PaymentStatus.SUCCESS, FROM, "10.50");
        save(7L, 2L, PaymentStatus.FAILED, TO, "20.25");
        save(7L, 3L, PaymentStatus.SUCCESS, "2027-01-01T00:00:00Z", "100.00");
        save(8L, 4L, PaymentStatus.SUCCESS, "2026-12-15T12:00:00Z", "5.00");
    }

    @Test
    void user_getsOnlyOwnPayments() throws Exception {
        mockMvc.perform(get("/api/payments/me").header(HttpHeaders.AUTHORIZATION, userToken(7L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].orderId", contains(1, 2, 3)));
    }

    @Test
    void user_canFilterOwnPayments() throws Exception {
        mockMvc.perform(get("/api/payments/me")
                        .param("status", "SUCCESS")
                        .param("orderId", "3")
                        .header(HttpHeaders.AUTHORIZATION, userToken(7L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].orderId", contains(3)));
    }

    @Test
    void user_cannotGetPaymentsOfAnotherUser() throws Exception {
        mockMvc.perform(get("/api/payments")
                        .param("userId", "8")
                        .header(HttpHeaders.AUTHORIZATION, userToken(7L)))
                .andExpect(status().isForbidden());
    }

    @Test
    void admin_canSearchAllPayments() throws Exception {
        mockMvc.perform(get("/api/payments")
                        .param("status", "SUCCESS")
                        .header(HttpHeaders.AUTHORIZATION, adminToken(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].orderId", contains(1, 3, 4)));
    }

    @Test
    void userTotal_sumsOwnPaymentsIncludingRangeBounds() throws Exception {
        mockMvc.perform(get("/api/payments/me/total")
                        .param("from", FROM)
                        .param("to", TO)
                        .header(HttpHeaders.AUTHORIZATION, userToken(7L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(30.75));
    }

    @Test
    void userTotal_withoutPayments_isZero() throws Exception {
        mockMvc.perform(get("/api/payments/me/total")
                        .param("from", FROM)
                        .param("to", TO)
                        .header(HttpHeaders.AUTHORIZATION, userToken(9L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void totalForAllUsers_isAvailableOnlyForAdmin() throws Exception {
        mockMvc.perform(get("/api/payments/total")
                        .param("from", FROM)
                        .param("to", TO)
                        .header(HttpHeaders.AUTHORIZATION, adminToken(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(35.75));

        mockMvc.perform(get("/api/payments/total")
                        .param("from", FROM)
                        .param("to", TO)
                        .header(HttpHeaders.AUTHORIZATION, userToken(7L)))
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidTokens_areRejected() throws Exception {
        mockMvc.perform(get("/api/payments/me").header(HttpHeaders.AUTHORIZATION, refreshToken(7L)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/payments/me").header(HttpHeaders.AUTHORIZATION, tokenSignedWithUnknownKey(7L)))
                .andExpect(status().isUnauthorized());
    }

    private void save(long userId, long orderId, PaymentStatus status, String timestamp, String amount) {
        Payment payment = new Payment();
        payment.setUserId(userId);
        payment.setOrderId(orderId);
        payment.setStatus(status);
        payment.setTimestamp(Instant.parse(timestamp));
        payment.setPaymentAmount(new BigDecimal(amount));
        paymentRepository.save(payment);
    }
}
