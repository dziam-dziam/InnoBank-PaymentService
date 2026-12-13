package com.innowise.paymentService.mapper;

import com.innowise.paymentService.model.dto.request.CreatePaymentDto;
import com.innowise.paymentService.model.dto.response.ResponsePaymentDto;
import com.innowise.paymentService.model.entity.Payment;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface PaymentMapper {

    ResponsePaymentDto toDto(Payment payment);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "orderId", source = "dto.orderId")
    @Mapping(target = "paymentAmount", source = "dto.paymentAmount")
    @Mapping(target = "userId", source = "userId")
    Payment toEntity(CreatePaymentDto dto, Long userId);
}
