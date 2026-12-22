package com.example.ordertracking.service.impl;

import com.example.ordertracking.dto.cart.OrderResponse;
import com.example.ordertracking.entity.Order;
import com.example.ordertracking.entity.OrderStatus;
import com.example.ordertracking.exception.ApplicationErrors;
import com.example.ordertracking.mapper.OrderMapper;
import com.example.ordertracking.repository.OrderRepository;
import com.example.ordertracking.service.OrderAdminService;
import com.example.ordertracking.service.OrderRollback;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class OrderAdminServiceImpl implements OrderAdminService {
    private final OrderRepository orderRepository;
    private final OrderRollback orderRollback;
    private final OrderMapper orderMapper;

    @Override
    public OrderResponse confirm(String orderId) {
        Order order = lockAndMove(orderId, OrderStatus.CONFIRMED);
        return orderMapper.toResponse(order);
    }

    @Override
    public OrderResponse reject(String orderId) {
        Order order = lockAndMove(orderId, OrderStatus.REJECTED);
        orderRollback.rollback(order);
        return orderMapper.toResponse(order);
    }

    private Order lockAndMove(String orderId, OrderStatus target) {
        Order order = orderRepository.findForUpdate(orderId)
                .orElseThrow(() -> ApplicationErrors.ORDER_NOT_FOUND);
        OrderStatus current = OrderStatus.from(order.getStatus());
        if (current == null || !current.canMoveTo(target)) {
            throw ApplicationErrors.ORDER_STATUS_INVALID;
        }
        order.setStatus(target.name());
        return order;
    }
}
