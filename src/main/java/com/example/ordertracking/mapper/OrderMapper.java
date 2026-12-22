package com.example.ordertracking.mapper;

import com.example.ordertracking.dto.cart.CartResponse;
import com.example.ordertracking.dto.cart.CheckoutRequest;
import com.example.ordertracking.dto.cart.OrderResponse;
import com.example.ordertracking.entity.CartItem;
import com.example.ordertracking.entity.Order;
import com.example.ordertracking.entity.OrderItem;
import com.example.ordertracking.entity.User;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.Named;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING,
        unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface OrderMapper {

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "user", source = "user")
    @Mapping(target = "status", constant = "PENDING")
    @Mapping(target = "subtotalAmount", source = "summary.subtotalAmount")
    @Mapping(target = "discountAmount", source = "summary.discountAmount")
    @Mapping(target = "shippingFee", source = "summary.shippingFee")
    @Mapping(target = "totalAmount", source = "summary.totalAmount")
    @Mapping(target = "recipientName", source = "request.recipientName", qualifiedByName = "trim")
    @Mapping(target = "recipientPhone", source = "request.recipientPhone", qualifiedByName = "trim")
    @Mapping(target = "shippingAddress", source = "request.shippingAddress", qualifiedByName = "trim")
    Order toOrder(CheckoutRequest request, CartResponse summary, User user);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "order", source = "order")
    @Mapping(target = "productVariant", source = "item.productVariant")
    @Mapping(target = "quantity", source = "item.quantity")
    @Mapping(target = "unitPrice", source = "item.productVariant.price")
    OrderItem toOrderItem(CartItem item, Order order);

    @Mapping(target = "currency", constant = "VND")
    OrderResponse toResponse(Order order);

    @Named("trim")
    default String trim(String value) {
        return value == null ? null : value.trim();
    }
}
