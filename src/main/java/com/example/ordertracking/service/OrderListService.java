package com.example.ordertracking.service;

import com.example.ordertracking.dto.PageResponse;
import com.example.ordertracking.dto.order.*;
import com.example.ordertracking.entity.*;
import com.example.ordertracking.repository.*;
import com.example.ordertracking.security.SecurityUtils;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderListService {
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final PaymentRepository paymentRepository;
    private final ShipmentRepository shipmentRepository;
    private final InventoryRepository inventoryRepository;

    public MyOrdersResponse myOrders(List<String> statuses, int page, int size) {
        String username = SecurityUtils.getCurrentUsername();
        Map<String, Long> counts = new LinkedHashMap<>();
        orderRepository.summarizeByUser(username).forEach(row -> counts.put(row.getStatus(), row.getOrders()));
        return new MyOrdersResponse(search(username, statuses, null, page, size), counts);
    }

    public PageResponse<OrderSummaryResponse> search(String username, List<String> statuses, String keyword,
            int page, int size) {
        List<String> wanted = statuses == null || statuses.isEmpty()
                ? Arrays.stream(OrderStatus.values()).map(Enum::name).toList() : statuses;
        String like = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT)
                .replace("!", "!!").replace("%", "!%").replace("_", "!_");
        Page<Order> orders = orderRepository.findOrders(username, wanted, like,
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 100),
                        Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id"))));
        return PageResponse.of(orders, summaries(orders.getContent()));
    }

    /** Nạp items, payment, shipment, tồn kho theo lô: số query không tăng theo số đơn. */
    private List<OrderSummaryResponse> summaries(List<Order> orders) {
        if (orders.isEmpty()) {
            return List.of();
        }
        List<String> ids = orders.stream().map(Order::getId).toList();
        Map<String, List<OrderItem>> items = orderItemRepository.findByOrderIdInAndDeletedFalseOrderByIdAsc(ids)
                .stream().collect(Collectors.groupingBy(i -> i.getOrder().getId()));
        Map<String, Payment> payments = paymentRepository.findByOrderIdInAndDeletedFalse(ids)
                .stream().collect(Collectors.toMap(p -> p.getOrder().getId(), p -> p, (a, b) -> a));
        Map<String, Shipment> shipments = shipmentRepository.findByOrderIdInAndDeletedFalse(ids)
                .stream().collect(Collectors.toMap(s -> s.getOrder().getId(), s -> s, (a, b) -> a));
        List<String> variantIds = items.values().stream().flatMap(List::stream)
                .map(i -> i.getProductVariant().getId()).distinct().toList();
        Map<String, Long> stock = variantIds.isEmpty() ? Map.of()
                : inventoryRepository.findByProductVariantIdInAndDeletedFalseOrderByIdAsc(variantIds).stream()
                        .collect(Collectors.groupingBy(i -> i.getProductVariant().getId(),
                                Collectors.summingLong(Inventory::getQuantityInStock)));

        return orders.stream().map(order -> {
            List<OrderSummaryResponse.Line> lines = items.getOrDefault(order.getId(), List.of()).stream()
                    .map(item -> {
                        ProductVariant variant = item.getProductVariant();
                        Product product = variant.getProduct();
                        return new OrderSummaryResponse.Line(product.getId(), variant.getId(), product.getName(),
                                variant.getName(), variant.getSku(), product.getProductThumb(), item.getQuantity(),
                                item.getUnitPrice(), stock.getOrDefault(variant.getId(), 0L));
                    }).toList();
            Payment payment = payments.get(order.getId());
            Shipment shipment = shipments.get(order.getId());
            return new OrderSummaryResponse(order.getId(), order.getStatus(), order.getCreatedAt(),
                    order.getTotalAmount(), lines.stream().mapToInt(OrderSummaryResponse.Line::quantity).sum(),
                    order.getRecipientName(), order.getRecipientPhone(), order.getShippingAddress(),
                    payment == null ? null : payment.getPaymentMethod(),
                    payment == null ? null : payment.getStatus(),
                    shipment == null ? null : shipment.getCarrier().getName(),
                    shipment == null ? null : shipment.getStatus(), lines);
        }).toList();
    }
}
