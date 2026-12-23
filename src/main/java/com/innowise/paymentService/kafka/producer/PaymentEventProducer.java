package com.innowise.paymentService.kafka.producer;

import com.innowise.paymentService.kafka.event.PaymentEvent;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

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

    /** Waits until Kafka confirms the event and throws an exception when it does not. */
    public void send(PaymentEvent event) {
        RecordMetadata metadata = kafkaTemplate.send(topic, String.valueOf(event.orderId()), event)
                .join()
                .getRecordMetadata();
        log.info("Sent {} for payment {} (order {}) to {}", event.eventType(), event.paymentId(), event.orderId(), metadata);
    }
}
