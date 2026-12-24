package com.innowise.paymentService.integration;

import com.innowise.paymentService.model.entity.Payment;
import com.innowise.paymentService.model.enums.PaymentStatus;
import jakarta.validation.ConstraintViolationException;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexInfo;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentRepositoryIT extends AbstractIntegrationTest {

    @Autowired
    private MongoTemplate mongoTemplate;

    @Test
    void amountIsStoredAsDecimalWithoutLosingPrecision() {
        paymentRepository.save(payment("99999999999999999.99"));

        Document stored = mongoTemplate.getCollection("payments").find().first();

        assertThat(stored).isNotNull();
        assertThat(stored.get("payment_amount")).isEqualTo(Decimal128.parse("99999999999999999.99"));
    }

    @Test
    void invalidPayment_isNotSaved() {
        assertThatThrownBy(() -> paymentRepository.save(payment("0.00")))
                .isInstanceOf(ConstraintViolationException.class);

        assertThat(paymentRepository.count()).isZero();
    }

    @Test
    void indexesAreCreatedOnStartup() {
        assertThat(mongoTemplate.indexOps(Payment.class).getIndexInfo())
                .extracting(IndexInfo::getName)
                .contains("order_id", "user_id", "status", "timestamp", "event_sent");
    }

    private static Payment payment(String amount) {
        Payment payment = new Payment();
        payment.setOrderId(1L);
        payment.setUserId(7L);
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setTimestamp(Instant.parse("2026-12-15T12:00:00Z"));
        payment.setPaymentAmount(new BigDecimal(amount));
        return payment;
    }
}
