package com.innowise.paymentService.repository;

import com.innowise.paymentService.model.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;

public interface PaymentRepository extends JpaRepository<Payment, Long>, JpaSpecificationExecutor<Payment> {

    @Query("""
            select coalesce(sum(p.paymentAmount), 0)
            from Payment p
            where p.userId = :userId
              and p.timestamp >= :from
              and p.timestamp <= :to
            """)
    BigDecimal sumByUserIdAndTimestampBetween(
            @Param("userId") Long userId,
            @Param("from") Instant from,
            @Param("to") Instant to
    );

    @Query("""
            select coalesce(sum(p.paymentAmount), 0)
            from Payment p
            where p.timestamp >= :from
              and p.timestamp <= :to
            """)
    BigDecimal sumByTimestampBetween(@Param("from") Instant from, @Param("to") Instant to);
}
