package com.innowise.paymentService.kafka.producer;

import com.innowise.paymentService.mapper.PaymentMapper;
import com.innowise.paymentService.model.entity.Payment;
import com.innowise.paymentService.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Sends events of saved payments in the background, so a Kafka outage neither slows down requests nor loses events.
 * An event may be sent twice, for example when the application stops before marking it as sent.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentEventScheduler {

    private final PaymentRepository paymentRepository;
    private final PaymentMapper paymentMapper;
    private final PaymentEventProducer paymentEventProducer;

    @Scheduled(fixedDelayString = "${app.kafka.send-interval}")
    public void sendUnsentEvents() {
        for (Payment payment : paymentRepository.findTop100ByEventSentFalseOrderByTimestamp()) {
            try {
                paymentEventProducer.send(paymentMapper.toCreatePaymentEvent(payment));
                paymentRepository.markEventAsSent(payment.getId());
            } catch (RuntimeException exception) {
                log.warn("Event for payment {} was not sent, it will be retried: {}",
                        payment.getId(), exception.getMessage());
                return;
            }
        }
    }
}
