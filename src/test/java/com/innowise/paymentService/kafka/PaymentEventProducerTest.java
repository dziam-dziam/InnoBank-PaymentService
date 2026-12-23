package com.innowise.paymentService.kafka;

import com.innowise.paymentService.kafka.event.PaymentEvent;
import com.innowise.paymentService.kafka.event.PaymentEventType;
import com.innowise.paymentService.kafka.producer.PaymentEventProducer;
import com.innowise.paymentService.model.enums.PaymentStatus;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentEventProducerTest {

    private static final String TOPIC = "payment-events";
    private static final PaymentEvent EVENT = new PaymentEvent(PaymentEventType.CREATE_PAYMENT, "payment-1", 3L, 7L,
            PaymentStatus.SUCCESS, new BigDecimal("49.99"), Instant.parse("2026-12-21T12:00:00Z"));

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, PaymentEvent> kafkaTemplate = mock(KafkaTemplate.class);
    private final PaymentEventProducer producer = new PaymentEventProducer(kafkaTemplate, TOPIC);

    @Test
    void send_usesOrderIdAsMessageKey() {
        RecordMetadata metadata = new RecordMetadata(new TopicPartition(TOPIC, 0), 0, 0, 0, 0, 0);
        when(kafkaTemplate.send(TOPIC, "3", EVENT))
                .thenReturn(CompletableFuture.completedFuture(new SendResult<>(null, metadata)));

        producer.send(EVENT);

        verify(kafkaTemplate).send(TOPIC, "3", EVENT);
    }

    @Test
    void send_throwsWhenKafkaDoesNotConfirm() {
        when(kafkaTemplate.send(TOPIC, "3", EVENT))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker down")));

        assertThatThrownBy(() -> producer.send(EVENT)).hasRootCauseMessage("broker down");
    }
}
