package com.example.ordertracking.mapper;

import com.example.ordertracking.dto.order.*;
import com.example.ordertracking.entity.*;
import org.mapstruct.*;
import java.util.List;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface OrderDetailMapper {
    @Mapping(target = "productId", source = "productVariant.product.id")
    @Mapping(target = "productVariantId", source = "productVariant.id")
    @Mapping(target = "productName", source = "productVariant.product.name")
    @Mapping(target = "variantName", source = "productVariant.name")
    @Mapping(target = "sku", source = "productVariant.sku")
    @Mapping(target = "thumbnail", source = "productVariant.product.productThumb")
    @Mapping(target = "color", source = "productVariant.color")
    @Mapping(target = "size", source = "productVariant.size")
    @Mapping(target = "lineTotal", expression = "java(Math.multiplyExact(item.getUnitPrice(), item.getQuantity().longValue()))")
    OrderItemResponse toItem(OrderItem item);

    PaymentResponse toPayment(Payment payment);

    @Mapping(target = "actor", source = "createdBy")
    TrackingEventResponse toEvent(TrackingLog log);

    @Mapping(target = "currency", constant = "VND")
    @Mapping(target = "status", source = "order.status")
    @Mapping(target = "payments", source = "payments")
    @Mapping(target = "items", source = "items")
    OrderDetailResponse toDetail(Order order, int totalQuantity, List<OrderItemResponse> items,
            List<PaymentResponse> payments);
}
