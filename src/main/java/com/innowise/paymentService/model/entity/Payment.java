package com.innowise.paymentService.model.entity;

import com.innowise.paymentService.model.enums.PaymentStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;
import java.time.Instant;

@Document(collection = "payments")
@Getter
@Setter
@NoArgsConstructor
public class Payment {

    @Id
    private String id;

    @NotNull(message = "Order id cannot be null")
    @Indexed
    @Field("order_id")
    private Long orderId;

    @NotNull(message = "User id cannot be null")
    @Indexed
    @Field("user_id")
    private Long userId;

    @NotNull(message = "Status cannot be null")
    @Indexed
    private PaymentStatus status;

    @NotNull(message = "Timestamp cannot be null")
    @Indexed
    private Instant timestamp;

    @NotNull(message = "Payment amount cannot be null")
    @DecimalMin(value = "0.01", message = "Payment amount must be greater than 0")
    @Digits(integer = 17, fraction = 2)
    @Field(name = "payment_amount", targetType = FieldType.DECIMAL128)
    private BigDecimal paymentAmount;

    /** False until Kafka confirms the CREATE_PAYMENT event. */
    @Indexed
    @Field("event_sent")
    private Boolean eventSent;

    @Override
    public final boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof Payment other)) {
            return false;
        }
        return getId() != null && getId().equals(other.getId());
    }

    @Override
    public final int hashCode() {
        return Payment.class.hashCode();
    }
}
