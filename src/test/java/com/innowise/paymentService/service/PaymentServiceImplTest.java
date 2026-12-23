package com.innowise.paymentService.service;

import com.innowise.paymentService.client.RandomNumberClient;
import com.innowise.paymentService.exception.PaymentNotFoundException;
import com.innowise.paymentService.exception.RandomNumberServiceUnavailableException;
import com.innowise.paymentService.mapper.PaymentMapperImpl;
import com.innowise.paymentService.model.dto.request.CreatePaymentDto;
import com.innowise.paymentService.model.dto.response.ResponsePaymentDto;
import com.innowise.paymentService.model.dto.response.ResponsePaymentTotalDto;
import com.innowise.paymentService.model.entity.Payment;
import com.innowise.paymentService.model.enums.PaymentStatus;
import com.innowise.paymentService.repository.PaymentRepository;
import com.innowise.paymentService.service.impl.PaymentServiceImpl;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.validation.beanvalidation.MethodValidationPostProcessor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@SpringJUnitConfig(PaymentServiceImplTest.Config.class)
class PaymentServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-12-13T12:00:00Z");
    private static final Instant FROM = Instant.parse("2026-12-01T00:00:00Z");
    private static final Instant TO = Instant.parse("2026-12-31T23:59:59Z");

    @Configuration
    @EnableMethodSecurity
    @Import({PaymentServiceImpl.class, PaymentMapperImpl.class})
    static class Config {
        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }

        @Bean
        static MethodValidationPostProcessor methodValidationPostProcessor() {
            return new MethodValidationPostProcessor();
        }
    }

    @Autowired
    private PaymentService paymentService;

    @MockitoBean
    private PaymentRepository paymentRepository;

    @MockitoBean
    private RandomNumberClient randomNumberClient;

    @Test
    @WithMockUser(username = "7", roles = "USER")
    void createPayment_withEvenRandomNumber_savesSuccessfulPayment() {
        when(randomNumberClient.getRandomNumber()).thenReturn(42L);
        returnSavedPaymentWithId("payment-1");

        ResponsePaymentDto result = paymentService.createPayment(7L, new CreatePaymentDto(3L, new BigDecimal("49.99")));

        ArgumentCaptor<Payment> saved = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).save(saved.capture());
        assertThat(saved.getValue().getUserId()).isEqualTo(7L);
        assertThat(saved.getValue().getOrderId()).isEqualTo(3L);
        assertThat(saved.getValue().getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(saved.getValue().getTimestamp()).isEqualTo(NOW);
        assertThat(saved.getValue().getEventSent()).isFalse();
        assertThat(result).isEqualTo(
                new ResponsePaymentDto("payment-1", 3L, 7L, PaymentStatus.SUCCESS, NOW, new BigDecimal("49.99")));
    }

    @Test
    @WithMockUser(username = "7", roles = "USER")
    void createPayment_withOddRandomNumber_savesFailedPayment() {
        when(randomNumberClient.getRandomNumber()).thenReturn(7L);
        returnSavedPaymentWithId("payment-2");

        ResponsePaymentDto result = paymentService.createPayment(7L, new CreatePaymentDto(3L, BigDecimal.TEN));

        assertThat(result.status()).isEqualTo(PaymentStatus.FAILED);
    }

    @Test
    @WithMockUser(username = "7", roles = "USER")
    void createPayment_whenRandomNumberServiceIsDown_doesNotSavePayment() {
        when(randomNumberClient.getRandomNumber())
                .thenThrow(new RandomNumberServiceUnavailableException("timeout"));

        assertThatThrownBy(() -> paymentService.createPayment(7L, new CreatePaymentDto(3L, BigDecimal.TEN)))
                .isInstanceOf(RandomNumberServiceUnavailableException.class);
        verifyNoInteractions(paymentRepository);
    }

    @Test
    @WithMockUser(username = "7", roles = "USER")
    void createPayment_withInvalidDto_isRejected() {
        assertThatThrownBy(() -> paymentService.createPayment(7L, new CreatePaymentDto(null, new BigDecimal("-1"))))
                .isInstanceOf(ConstraintViolationException.class);
        verifyNoInteractions(randomNumberClient, paymentRepository);
    }

    @Test
    @WithMockUser(username = "7", roles = "USER")
    void createPayment_withoutDto_isRejected() {
        assertThatThrownBy(() -> paymentService.createPayment(7L, null))
                .isInstanceOf(ConstraintViolationException.class);
        verifyNoInteractions(randomNumberClient, paymentRepository);
    }

    @Test
    @WithMockUser(username = "7", roles = "USER")
    void createPayment_forAnotherUser_isDenied() {
        assertThatThrownBy(() -> paymentService.createPayment(8L, new CreatePaymentDto(3L, BigDecimal.TEN)))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(randomNumberClient, paymentRepository);
    }

    @Test
    @WithMockUser(username = "7", roles = "USER")
    void getPayment_returnsOwnPayment() {
        when(paymentRepository.findById("payment-1")).thenReturn(Optional.of(payment("payment-1", 3L, 7L)));

        assertThat(paymentService.getPayment("payment-1")).isEqualTo(
                new ResponsePaymentDto("payment-1", 3L, 7L, PaymentStatus.SUCCESS, NOW, BigDecimal.TEN));
    }

    @Test
    @WithMockUser(username = "7", roles = "USER")
    void getPayment_ofAnotherUser_isDenied() {
        when(paymentRepository.findById("payment-2")).thenReturn(Optional.of(payment("payment-2", 3L, 8L)));

        assertThatThrownBy(() -> paymentService.getPayment("payment-2"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @WithMockUser(username = "1", roles = "ADMIN")
    void getPayment_adminCanReadAnyPayment() {
        when(paymentRepository.findById("payment-2")).thenReturn(Optional.of(payment("payment-2", 3L, 8L)));

        assertThat(paymentService.getPayment("payment-2").userId()).isEqualTo(8L);
    }

    @Test
    @WithMockUser(username = "7", roles = "USER")
    void getPayment_whenMissing_throwsNotFound() {
        when(paymentRepository.findById("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> paymentService.getPayment("missing"))
                .isInstanceOf(PaymentNotFoundException.class);
    }

    @Test
    @WithMockUser(username = "7", roles = "USER")
    @SuppressWarnings("unchecked")
    void getPayments_userCanSearchOwnPayments() {
        Payment payment = payment("payment-1", 3L, 7L);
        when(paymentRepository.findAll(any(Example.class), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(payment)));

        Page<ResponsePaymentDto> result =
                paymentService.getPayments(7L, null, PaymentStatus.SUCCESS, PageRequest.of(0, 20));

        assertThat(result.getContent()).extracting(ResponsePaymentDto::id).containsExactly("payment-1");
        ArgumentCaptor<Example<Payment>> filter = ArgumentCaptor.forClass(Example.class);
        verify(paymentRepository).findAll(filter.capture(), any(PageRequest.class));
        assertThat(filter.getValue().getProbe().getUserId()).isEqualTo(7L);
        assertThat(filter.getValue().getProbe().getStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(filter.getValue().getProbe().getOrderId()).isNull();
    }

    @Test
    @WithMockUser(username = "7", roles = "USER")
    void getPayments_userCannotSearchWithoutOwnUserId() {
        assertThatThrownBy(() -> paymentService.getPayments(null, 3L, null, PageRequest.of(0, 20)))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> paymentService.getPayments(8L, null, null, PageRequest.of(0, 20)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @WithMockUser(username = "1", roles = "ADMIN")
    @SuppressWarnings("unchecked")
    void getPayments_adminCanSearchByAnyFilter() {
        when(paymentRepository.findAll(any(Example.class), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(payment("payment-1", 3L, 7L), payment("payment-2", 3L, 8L))));

        Page<ResponsePaymentDto> result = paymentService.getPayments(null, 3L, null, PageRequest.of(0, 20));

        assertThat(result.getContent()).hasSize(2);
    }

    @Test
    @WithMockUser(username = "7", roles = "USER")
    @SuppressWarnings("unchecked")
    void getPayments_passesPageableAndMapsAllFields() {
        PageRequest pageable = PageRequest.of(2, 5);
        when(paymentRepository.findAll(any(Example.class), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(payment("payment-1", 3L, 7L)), pageable, 11));

        Page<ResponsePaymentDto> result = paymentService.getPayments(7L, null, null, pageable);

        assertThat(result.getTotalElements()).isEqualTo(11);
        assertThat(result.getContent()).containsExactly(
                new ResponsePaymentDto("payment-1", 3L, 7L, PaymentStatus.SUCCESS, NOW, BigDecimal.TEN));
    }

    @Test
    @WithMockUser(username = "1", roles = "ADMIN")
    void getPayments_withInvalidArguments_isRejected() {
        PageRequest pageable = PageRequest.of(0, 20);

        assertThatThrownBy(() -> paymentService.getPayments(-1L, null, null, pageable))
                .isInstanceOf(ConstraintViolationException.class);
        assertThatThrownBy(() -> paymentService.getPayments(null, 0L, null, pageable))
                .isInstanceOf(ConstraintViolationException.class);
        assertThatThrownBy(() -> paymentService.getPayments(null, null, null, null))
                .isInstanceOf(ConstraintViolationException.class);
        verifyNoInteractions(paymentRepository);
    }

    @Test
    @WithMockUser(username = "7", roles = "USER")
    void getUserTotal_returnsSumForCurrentUser() {
        when(paymentRepository.sumByUserIdAndTimestampBetween(7L, FROM, TO)).thenReturn(Optional.of(new BigDecimal("150.00")));

        ResponsePaymentTotalDto result = paymentService.getUserTotal(7L, FROM, TO);

        assertThat(result).isEqualTo(new ResponsePaymentTotalDto(7L, FROM, TO, new BigDecimal("150.00")));
    }

    @Test
    @WithMockUser(username = "7", roles = "USER")
    void getUserTotal_rejectsReversedRange() {
        assertThatThrownBy(() -> paymentService.getUserTotal(7L, TO, FROM))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @WithMockUser(username = "7", roles = "USER")
    void getUserTotal_acceptsRangeOfSingleInstant() {
        when(paymentRepository.sumByUserIdAndTimestampBetween(7L, FROM, FROM)).thenReturn(Optional.of(BigDecimal.ZERO));

        assertThat(paymentService.getUserTotal(7L, FROM, FROM).total()).isZero();
    }

    @Test
    @WithMockUser(username = "7", roles = "USER")
    void getUserTotal_withoutPayments_isZero() {
        when(paymentRepository.sumByUserIdAndTimestampBetween(7L, FROM, TO)).thenReturn(Optional.empty());

        assertThat(paymentService.getUserTotal(7L, FROM, TO).total()).isZero();
    }

    @Test
    @WithMockUser(username = "7", roles = "USER")
    void getUserTotal_forAnotherUser_isDenied() {
        assertThatThrownBy(() -> paymentService.getUserTotal(8L, FROM, TO))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(paymentRepository);
    }

    @Test
    @WithMockUser(username = "7", roles = "USER")
    void getUserTotal_withMissingDates_isRejected() {
        assertThatThrownBy(() -> paymentService.getUserTotal(7L, null, TO))
                .isInstanceOf(ConstraintViolationException.class);
        assertThatThrownBy(() -> paymentService.getUserTotal(7L, FROM, null))
                .isInstanceOf(ConstraintViolationException.class);
        verifyNoInteractions(paymentRepository);
    }

    @Test
    @WithMockUser(username = "1", roles = "ADMIN")
    void getTotalForAllUsers_adminGetsSum() {
        when(paymentRepository.sumByTimestampBetween(FROM, TO)).thenReturn(Optional.of(new BigDecimal("1000.00")));

        ResponsePaymentTotalDto result = paymentService.getTotalForAllUsers(FROM, TO);

        assertThat(result.total()).isEqualByComparingTo("1000.00");
        assertThat(result.userId()).isNull();
    }

    @Test
    @WithMockUser(username = "7", roles = "USER")
    void getTotalForAllUsers_userIsDenied() {
        assertThatThrownBy(() -> paymentService.getTotalForAllUsers(FROM, TO))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @WithMockUser(username = "1", roles = "ADMIN")
    void getTotalForAllUsers_rejectsReversedRange() {
        assertThatThrownBy(() -> paymentService.getTotalForAllUsers(TO, FROM))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(paymentRepository);
    }

    @Test
    @WithMockUser(username = "1", roles = "ADMIN")
    void getTotalForAllUsers_withMissingDates_isRejected() {
        assertThatThrownBy(() -> paymentService.getTotalForAllUsers(null, TO))
                .isInstanceOf(ConstraintViolationException.class);
        assertThatThrownBy(() -> paymentService.getTotalForAllUsers(FROM, null))
                .isInstanceOf(ConstraintViolationException.class);
        verifyNoInteractions(paymentRepository);
    }

    private void returnSavedPaymentWithId(String id) {
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> {
            Payment payment = invocation.getArgument(0);
            payment.setId(id);
            return payment;
        });
    }

    private static Payment payment(String id, Long orderId, Long userId) {
        Payment payment = new Payment();
        payment.setId(id);
        payment.setOrderId(orderId);
        payment.setUserId(userId);
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setTimestamp(NOW);
        payment.setPaymentAmount(BigDecimal.TEN);
        return payment;
    }
}
