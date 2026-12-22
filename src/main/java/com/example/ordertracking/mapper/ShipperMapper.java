package com.example.ordertracking.mapper;

import com.example.ordertracking.dto.shipper.PendingOrderResponse;
import com.example.ordertracking.dto.shipper.ShipmentResponse;
import com.example.ordertracking.entity.Order;
import com.example.ordertracking.entity.Shipment;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ShipperMapper {

    @Mapping(target = "orderId", source = "order.id")
    PendingOrderResponse toPending(Order order, long totalQuantity);

    @Mapping(target = "id", source = "shipment.id")
    @Mapping(target = "status", source = "shipment.status")
    @Mapping(target = "carrierName", source = "shipment.carrier.name")
    @Mapping(target = "orderId", source = "shipment.order.id")
    @Mapping(target = "orderStatus", source = "shipment.order.status")
    @Mapping(target = "recipientName", source = "shipment.order.recipientName")
    @Mapping(target = "recipientPhone", source = "shipment.order.recipientPhone")
    @Mapping(target = "shippingAddress", source = "shipment.order.shippingAddress")
    @Mapping(target = "totalAmount", source = "shipment.order.totalAmount")
    ShipmentResponse toShipment(Shipment shipment, long totalQuantity);
}
