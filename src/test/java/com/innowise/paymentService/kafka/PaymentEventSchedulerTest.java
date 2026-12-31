package com.innowise.paymentService.kafka;

import com.innowise.paymentService.kafka.event.PaymentEvent;
import com.innowise.paymentService.kafka.event.PaymentEventType;
import com.innowise.paymentService.kafka.producer.PaymentEventProducer;
import com.innowise.paymentService.kafka.producer.PaymentEventScheduler;
import com.innowise.paymentService.mapper.PaymentMapperImpl;
import com.innowise.paymentService.model.entity.Payment;
import com.innowise.paymentService.model.enums.PaymentStatus;
import com.innowise.paymentService.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.KafkaException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentEventSchedulerTest {

    private static final Instant NOW = Instant.parse("2026-12-13T12:00:00Z");

    private final PaymentRepository paymentRepository = mock(PaymentRepository.class);
    private final PaymentEventProducer producer = mock(PaymentEventProducer.class);
    private final PaymentEventScheduler scheduler =
            new PaymentEventScheduler(paymentRepository, new PaymentMapperImpl(), producer);

    @BeforeEach
    void setUnsentPayments() {
        when(paymentRepository.findTop100ByEventSentFalseOrderByTimestamp())
                .thenReturn(List.of(payment("payment-1", 3L), payment("payment-2", 4L)));
    }

    @Test
    void sendsEventsAndMarksThemAsSent() {
        scheduler.sendUnsentEvents();

        verify(producer).send(event("payment-1", 3L));
        verify(producer).send(event("payment-2", 4L));
        verify(paymentRepository).markEventAsSent("payment-1");
        verify(paymentRepository).markEventAsSent("payment-2");
    }

    @Test
    void whenKafkaIsDown_stopsAndLeavesEventsUnsent() {
        doThrow(new KafkaException("Send failed")).when(producer).send(any());

        scheduler.sendUnsentEvents();

        verify(producer, times(1)).send(any());
        verify(paymentRepository, never()).markEventAsSent(any());
    }

    private static PaymentEvent event(String paymentId, Long orderId) {
        return new PaymentEvent(PaymentEventType.CREATE_PAYMENT, paymentId, orderId, 7L,
                PaymentStatus.SUCCESS, BigDecimal.TEN, NOW);
    }

    private static Payment payment(String id, Long orderId) {
        Payment payment = new Payment();
        payment.setId(id);
        payment.setOrderId(orderId);
        payment.setUserId(7L);
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setTimestamp(NOW);
        payment.setPaymentAmount(BigDecimal.TEN);
        payment.setEventSent(false);
        return payment;
    }
}
