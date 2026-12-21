package com.innowise.paymentService.kafka;

import com.innowise.paymentService.kafka.event.PaymentEvent;
import com.innowise.paymentService.kafka.event.PaymentEventType;
import com.innowise.paymentService.kafka.producer.PaymentEventProducer;
import com.innowise.paymentService.model.enums.PaymentStatus;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentEventProducerTest {

    private static final String TOPIC = "payment-events";

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, PaymentEvent> kafkaTemplate = mock(KafkaTemplate.class);
    private final PaymentEventProducer producer = new PaymentEventProducer(kafkaTemplate, TOPIC);

    @Test
    void send_usesOrderIdAsMessageKeyAndSurvivesKafkaFailure() {
        PaymentEvent event = new PaymentEvent(PaymentEventType.CREATE_PAYMENT, 1L, 3L, 7L,
                PaymentStatus.SUCCESS, new BigDecimal("49.99"), Instant.parse("2026-12-21T12:00:00Z"));
        when(kafkaTemplate.send(TOPIC, "3", event))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker down")));

        producer.send(event);

        verify(kafkaTemplate).send(TOPIC, "3", event);
    }

    @Test
    void send_doesNotBlockWhileKafkaIsStillSending() {
        PaymentEvent event = new PaymentEvent(PaymentEventType.CREATE_PAYMENT, 2L, 4L, 7L,
                PaymentStatus.FAILED, BigDecimal.TEN, Instant.parse("2026-12-21T12:00:00Z"));
        when(kafkaTemplate.send(TOPIC, "4", event))
                .thenReturn(new CompletableFuture<SendResult<String, PaymentEvent>>());

        producer.send(event);

        verify(kafkaTemplate).send(TOPIC, "4", event);
    }
}
