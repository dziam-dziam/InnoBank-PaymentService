package com.innowise.paymentService.specification;

import com.innowise.paymentService.model.entity.Payment;
import com.innowise.paymentService.model.enums.PaymentStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

public final class PaymentSpecifications {

    private PaymentSpecifications() {
    }

    public static Specification<Payment> filter(Long userId, Long orderId, PaymentStatus status) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (userId != null) {
                predicates.add(builder.equal(root.get("userId"), userId));
            }
            if (orderId != null) {
                predicates.add(builder.equal(root.get("orderId"), orderId));
            }
            if (status != null) {
                predicates.add(builder.equal(root.get("status"), status));
            }

            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }
}
