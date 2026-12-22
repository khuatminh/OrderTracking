package com.example.ordertracking.service.impl;

import com.example.ordertracking.dto.order.OrderDetailResponse;
import com.example.ordertracking.dto.order.OrderItemResponse;
import com.example.ordertracking.dto.order.PaymentResponse;
import com.example.ordertracking.dto.order.OrderTrackingResponse;
import com.example.ordertracking.dto.order.TrackingEventResponse;
import com.example.ordertracking.entity.*;
import com.example.ordertracking.repository.ShipmentRepository;
import com.example.ordertracking.repository.TrackingLogRepository;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import com.example.ordertracking.exception.ApplicationErrors;
import com.example.ordertracking.mapper.OrderDetailMapper;
import com.example.ordertracking.repository.OrderItemRepository;
import com.example.ordertracking.repository.OrderRepository;
import com.example.ordertracking.repository.PaymentRepository;
import com.example.ordertracking.security.SecurityUtils;
import com.example.ordertracking.service.OrderQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderQueryServiceImpl implements OrderQueryService {
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final PaymentRepository paymentRepository;
    private final ShipmentRepository shipmentRepository;
    private final TrackingLogRepository trackingLogRepository;
    private final OrderDetailMapper mapper;

    static final String ORDER_PLACED = "ORDER_PLACED";

    @Override
    public OrderDetailResponse getMyOrder(String orderId) {
        return detail(myOrder(orderId));
    }

    @Override
    public OrderTrackingResponse getMyOrderTracking(String orderId) {
        Order order = myOrder(orderId);
        OrderTrackingResponse response = new OrderTrackingResponse();
        response.setOrderId(order.getId());
        response.setOrderStatus(order.getStatus());

        List<TrackingEventResponse> timeline = new ArrayList<>();
        Shipment shipment = shipmentRepository.findByOrderIdAndDeletedFalse(order.getId()).orElse(null);
        if (shipment != null) {
            fillShipment(response, shipment);
            for (TrackingLog log : trackingLogRepository
                    .findByShipmentIdAndDeletedFalseOrderByOccurredAtDescIdDesc(shipment.getId())) {
                timeline.add(mapper.toEvent(log));
            }
        }
        for (TrackingEventResponse event : timeline) {
            if (event.getLocation() != null && !event.getLocation().isBlank()) {
                response.setCurrentLocation(event.getLocation());
                break;
            }
        }
        timeline.add(new TrackingEventResponse(ORDER_PLACED, null, "Đơn hàng đã được tạo",
                order.getCreatedBy(), order.getCreatedAt()));
        response.setTimeline(timeline);
        return response;
    }

    private void fillShipment(OrderTrackingResponse response, Shipment shipment) {
        Carrier carrier = shipment.getCarrier();
        response.setTrackingNumber(shipment.getTrackingNumber());
        response.setShipmentStatus(shipment.getStatus());
        response.setCarrierName(carrier.getName());
        response.setCarrierCode(carrier.getCode());
        response.setCarrierPhone(carrier.getPhoneNumber());
        response.setShippedAt(shipment.getShippedAt());
        response.setDeliveredAt(shipment.getDeliveredAt());
        response.setEstimatedDeliveryAt(shipment.getEstimatedDeliveryAt());
        if (shipment.getDeliveredAt() == null && shipment.getEstimatedDeliveryAt() != null) {
            long days = ChronoUnit.DAYS.between(LocalDate.now(), shipment.getEstimatedDeliveryAt().toLocalDate());
            response.setDaysRemaining(Math.max(0, days));
        }
    }

    private Order myOrder(String id) {
        return orderRepository.findByIdAndUserUsernameAndDeletedFalseAndUserDeletedFalse(
                id, SecurityUtils.getCurrentUsername()).orElseThrow(() -> ApplicationErrors.ORDER_NOT_FOUND);
    }

    private OrderDetailResponse detail(Order order) {
        List<OrderItem> orderItems = orderItemRepository.findByOrderIdAndDeletedFalseOrderByIdAsc(order.getId());
        List<OrderItemResponse> items = new ArrayList<>();
        int totalQuantity = 0;

        for (OrderItem orderItem : orderItems) {
            OrderItemResponse itemResponse = mapper.toItem(orderItem);
            items.add(itemResponse);
            totalQuantity += itemResponse.getQuantity();
        }

        List<Payment> orderPayments = paymentRepository.findByOrderIdAndDeletedFalseOrderByCreatedAtDescIdDesc(order.getId());
        List<PaymentResponse> payments = new ArrayList<>();

        for (Payment payment : orderPayments) {
            PaymentResponse paymentResponse = mapper.toPayment(payment);
            payments.add(paymentResponse);
        }

        return mapper.toDetail(order, totalQuantity, items, payments);
    }
}
