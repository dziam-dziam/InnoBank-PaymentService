package com.innowise.paymentService.repository;

import com.innowise.paymentService.model.entity.Payment;
import org.springframework.data.mongodb.repository.Aggregation;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.data.mongodb.repository.Update;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends MongoRepository<Payment, String> {

    /** Empty when no payment matches. */
    @Aggregation(pipeline = {
            "{ $match: { user_id: ?0, timestamp: { $gte: ?1, $lte: ?2 } } }",
            "{ $group: { _id: null, total: { $sum: '$payment_amount' } } }"
    })
    Optional<BigDecimal> sumByUserIdAndTimestampBetween(Long userId, Instant from, Instant to);

    /** Empty when no payment matches. */
    @Aggregation(pipeline = {
            "{ $match: { timestamp: { $gte: ?0, $lte: ?1 } } }",
            "{ $group: { _id: null, total: { $sum: '$payment_amount' } } }"
    })
    Optional<BigDecimal> sumByTimestampBetween(Instant from, Instant to);

    List<Payment> findTop100ByEventSentFalseOrderByTimestamp();

    @Query("{ _id: ?0 }")
    @Update("{ $set: { event_sent: true } }")
    void markEventAsSent(String id);
}
