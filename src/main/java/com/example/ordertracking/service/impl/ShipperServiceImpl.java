package com.example.ordertracking.service.impl;

import com.example.ordertracking.service.ReturnService;
import com.example.ordertracking.dto.shipper.PendingOrderResponse;
import com.example.ordertracking.dto.shipper.ShipmentResponse;
import com.example.ordertracking.dto.shipper.UpdateShipmentStatusRequest;
import com.example.ordertracking.entity.Carrier;
import com.example.ordertracking.entity.Order;
import com.example.ordertracking.entity.OrderStatus;
import com.example.ordertracking.entity.Payment;
import com.example.ordertracking.entity.Shipment;
import com.example.ordertracking.entity.ShipmentStatus;
import com.example.ordertracking.entity.TrackingLog;
import com.example.ordertracking.entity.User;
import com.example.ordertracking.exception.ApplicationErrors;
import com.example.ordertracking.mapper.ShipperMapper;
import com.example.ordertracking.repository.CarrierRepository;
import com.example.ordertracking.repository.OrderItemRepository;
import com.example.ordertracking.repository.OrderRepository;
import com.example.ordertracking.repository.PaymentRepository;
import com.example.ordertracking.repository.ShipmentRepository;
import com.example.ordertracking.repository.TrackingLogRepository;
import com.example.ordertracking.repository.UserRepository;
import com.example.ordertracking.security.SecurityUtils;
import com.example.ordertracking.service.DeliveryProofStorage;
import com.example.ordertracking.service.OrderRollback;
import com.example.ordertracking.service.ShipperService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class ShipperServiceImpl implements ShipperService {
    private static final int DELIVERY_DAYS = 3;

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ShipmentRepository shipmentRepository;
    private final TrackingLogRepository trackingLogRepository;
    private final CarrierRepository carrierRepository;
    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final DeliveryProofStorage storage;
    private final OrderRollback orderRollback;
    private final ReturnService returnService;
    private final ShipperMapper mapper;

    @Override
    @Transactional(readOnly = true)
    public List<PendingOrderResponse> pendingOrders() {
        List<Order> orders = orderRepository.findByStatusAndDeletedFalseOrderByCreatedAtAscIdAsc(
                OrderStatus.CONFIRMED.name());
        Map<String, Long> quantities = quantities(orders.stream().map(Order::getId).toList());
        List<PendingOrderResponse> result = new ArrayList<>();
        for (Order order : orders) {
            result.add(mapper.toPending(order, quantities.getOrDefault(order.getId(), 0L)));
        }
        return result;
    }
    @Override
    public ShipmentResponse pickup(String orderId) {
        Order order = orderRepository.findForUpdate(orderId).orElseThrow(() -> ApplicationErrors.ORDER_NOT_FOUND);
        Carrier carrier = carrierRepository.findFirstByIsActiveTrueAndDeletedFalseOrderByCreatedAtAscIdAsc()
                .orElseThrow(() -> ApplicationErrors.NO_ACTIVE_CARRIER);
        User shipper = currentUser();
        moveOrder(order, OrderStatus.SHIPPING);

        LocalDateTime now = LocalDateTime.now();
        Shipment shipment = new Shipment();
        shipment.setOrder(order);
        shipment.setCarrier(carrier);
        shipment.setShipper(shipper);
        shipment.setStatus(ShipmentStatus.PICKED_UP.name());
        shipment.setTrackingNumber(newTrackingNumber());
        shipment.setShippedAt(now);
        shipment.setEstimatedDeliveryAt(now.plusDays(DELIVERY_DAYS));
        shipmentRepository.save(shipment);
        addLog(shipment, ShipmentStatus.PICKED_UP, null, "Shipper đã lấy hàng", now);
        return toResponse(shipment);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShipmentResponse> myShipments() {
        List<Shipment> shipments = shipmentRepository.findByShipperUsernameAndStatusInAndDeletedFalseOrderByCreatedAtAscIdAsc(
                SecurityUtils.getCurrentUsername(), ShipmentStatus.ACTIVE);
        Map<String, Long> quantities = quantities(shipments.stream().map(s -> s.getOrder().getId()).toList());
        List<ShipmentResponse> result = new ArrayList<>();
        for (Shipment shipment : shipments) {
            result.add(mapper.toShipment(shipment, quantities.getOrDefault(shipment.getOrder().getId(), 0L)));
        }
        return result;
    }

    @Override
    public ShipmentResponse updateStatus(String shipmentId, UpdateShipmentStatusRequest request) {
        ShipmentStatus target = request.getStatus();
        if (target == ShipmentStatus.PICKED_UP || target == ShipmentStatus.DELIVERED) {
            throw ApplicationErrors.SHIPMENT_STATUS_INVALID;
        }
        String note = trimToNull(request.getNote());
        if (target == ShipmentStatus.FAILED && note == null) {
            throw ApplicationErrors.FAILED_REASON_REQUIRED;
        }
        Shipment shipment = myShipmentForUpdate(shipmentId);
        moveShipment(shipment, target);
        if (target == ShipmentStatus.FAILED) {
            moveOrder(shipment.getOrder(), OrderStatus.CANCELLED);
            orderRollback.rollback(shipment.getOrder());
            returnService.recordFailedDelivery(shipment.getOrder(), note);
        }
        addLog(shipment, target, trimToNull(request.getLocation()), note, LocalDateTime.now());
        return toResponse(shipment);
    }

    @Override
    public ShipmentResponse deliver(String shipmentId, MultipartFile photo, MultipartFile signature, String location) {
        storage.validate(photo);
        storage.validate(signature);
        Shipment shipment = myShipmentForUpdate(shipmentId);
        moveShipment(shipment, ShipmentStatus.DELIVERED);
        moveOrder(shipment.getOrder(), OrderStatus.DELIVERED);

        LocalDateTime now = LocalDateTime.now();
        shipment.setDeliveredAt(now);
        shipment.setProofPhotoUrl(storage.save(shipment.getId(), "photo", photo));
        shipment.setSignatureUrl(storage.save(shipment.getId(), "signature", signature));
        for (Payment payment : paymentRepository.findByOrderIdAndDeletedFalseOrderByCreatedAtDescIdDesc(
                shipment.getOrder().getId())) {
            if ("COD".equals(payment.getPaymentMethod()) && "PENDING".equals(payment.getStatus())) {
                payment.setStatus("PAID");
                payment.setPaidAt(now);
            }
        }
        addLog(shipment, ShipmentStatus.DELIVERED, trimToNull(location),
                "Đã giao, có ảnh đồng kiểm và chữ ký người nhận", now);
        return toResponse(shipment);
    }

    private Shipment myShipmentForUpdate(String shipmentId) {
        Shipment shipment = shipmentRepository.findForUpdate(shipmentId)
                .orElseThrow(() -> ApplicationErrors.SHIPMENT_NOT_FOUND);
        User shipper = shipment.getShipper();
        if (shipper == null || !shipper.getUsername().equals(SecurityUtils.getCurrentUsername())) {
            throw ApplicationErrors.SHIPMENT_NOT_FOUND;
        }
        return shipment;
    }

    private void moveShipment(Shipment shipment, ShipmentStatus target) {
        ShipmentStatus current = ShipmentStatus.from(shipment.getStatus());
        if (current == null || !current.canMoveTo(target)) {
            throw ApplicationErrors.SHIPMENT_STATUS_INVALID;
        }
        shipment.setStatus(target.name());
    }

    private void moveOrder(Order order, OrderStatus target) {
        OrderStatus current = OrderStatus.from(order.getStatus());
        if (current == null || !current.canMoveTo(target)) {
            throw ApplicationErrors.ORDER_STATUS_INVALID;
        }
        order.setStatus(target.name());
    }

    private void addLog(Shipment shipment, ShipmentStatus status, String location, String note, LocalDateTime at) {
        TrackingLog log = new TrackingLog();
        log.setShipment(shipment);
        log.setStatus(status.name());
        log.setLocation(location);
        log.setNote(note);
        log.setOccurredAt(at);
        trackingLogRepository.save(log);
    }

    private ShipmentResponse toResponse(Shipment shipment) {
        Map<String, Long> quantities = quantities(List.of(shipment.getOrder().getId()));
        return mapper.toShipment(shipment, quantities.getOrDefault(shipment.getOrder().getId(), 0L));
    }

    private Map<String, Long> quantities(List<String> orderIds) {
        Map<String, Long> result = new HashMap<>();
        if (orderIds.isEmpty()) {
            return result;
        }
        for (OrderItemRepository.OrderQuantity row : orderItemRepository.sumQuantityByOrderIds(orderIds)) {
            result.put(row.getOrderId(), row.getQuantity());
        }
        return result;
    }

    private User currentUser() {
        User user = userRepository.findByUsername(SecurityUtils.getCurrentUsername());
        if (user == null || Boolean.TRUE.equals(user.getDeleted())) {
            throw ApplicationErrors.SHIPMENT_NOT_FOUND;
        }
        return user;
    }

    private static String newTrackingNumber() {
        return "SHP-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-"
                + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private static String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
