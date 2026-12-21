package com.innowise.paymentService.kafka.producer;

import com.innowise.paymentService.kafka.event.PaymentEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
public class PaymentEventProducer {

    private final KafkaTemplate<String, PaymentEvent> kafkaTemplate;
    private final String topic;

    public PaymentEventProducer(KafkaTemplate<String, PaymentEvent> kafkaTemplate,
            @Value("${app.kafka.topics.payment-events}") String topic
    ) {
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void send(PaymentEvent event) {
        kafkaTemplate.send(topic, String.valueOf(event.orderId()), event)
                .whenComplete((result, exception) -> {
                    if (exception != null) {
                        log.error("Failed to send {} for payment {} (order {})",
                                event.eventType(), event.paymentId(), event.orderId(), exception);
                    } else {
                        log.info("Sent {} for payment {} (order {}) to {}-{}@{}",
                                event.eventType(), event.paymentId(), event.orderId(),
                                result.getRecordMetadata().topic(),
                                result.getRecordMetadata().partition(),
                                result.getRecordMetadata().offset());
                    }
                });
    }
}
