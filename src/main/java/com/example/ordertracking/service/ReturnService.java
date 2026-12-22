package com.example.ordertracking.service;

import com.example.ordertracking.dto.PageResponse;
import com.example.ordertracking.dto.returns.*;
import com.example.ordertracking.entity.*;
import com.example.ordertracking.exception.ApplicationErrors;
import com.example.ordertracking.repository.*;
import com.example.ordertracking.security.SecurityUtils;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class ReturnService {
    public static final String CUSTOMER_REQUEST = "CUSTOMER_REQUEST";
    public static final String FAILED_DELIVERY = "FAILED_DELIVERY";

    private final ReturnRequestRepository returns;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final OrderRollback orderRollback;

    public ReturnResponse request(String orderId, String reason) {
        Order order = orderRepository.findForUpdate(orderId)
                .filter(o -> o.getUser().getUsername().equals(SecurityUtils.getCurrentUsername()))
                .orElseThrow(() -> ApplicationErrors.ORDER_NOT_FOUND);
        if (!OrderStatus.DELIVERED.name().equals(order.getStatus()) || returns.existsByOrderId(orderId)) {
            throw ApplicationErrors.RETURN_NOT_ALLOWED;
        }
        return ReturnResponse.of(create(order, CUSTOMER_REQUEST, reason.trim(), ReturnStatus.PENDING,
                order.getTotalAmount()));
    }

    /** Giao thất bại: kho đã được hoàn ngay lúc đó nên vào thẳng RESTOCKED, chờ hoàn tiền nếu đã trả trước. */
    public void recordFailedDelivery(Order order, String reason) {
        boolean prepaid = paymentRepository.findByOrderIdAndDeletedFalseOrderByCreatedAtDescIdDesc(order.getId())
                .stream().anyMatch(p -> "REFUND_PENDING".equals(p.getStatus()));
        create(order, FAILED_DELIVERY, reason, ReturnStatus.RESTOCKED, prepaid ? order.getTotalAmount() : 0);
    }

    private ReturnRequest create(Order order, String origin, String reason, ReturnStatus status, long refund) {
        ReturnRequest request = new ReturnRequest();
        request.setOrder(order);
        request.setOrigin(origin);
        request.setReason(reason);
        request.setStatus(status.name());
        request.setRefundAmount(refund);
        return returns.save(request);
    }

    @Transactional(readOnly = true)
    public PageResponse<ReturnResponse> list(ReturnStatus status, int page, int size) {
        List<String> statuses = status == null
                ? Arrays.stream(ReturnStatus.values()).map(Enum::name).toList() : List.of(status.name());
        Page<ReturnRequest> result = returns.findByStatusInAndDeletedFalse(statuses, PageRequest.of(
                Math.max(page, 0), Math.clamp(size, 1, 100), Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id"))));
        return PageResponse.of(result, result.getContent().stream().map(ReturnResponse::of).toList());
    }

    @Transactional(readOnly = true)
    public ReturnStatsResponse stats() {
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (ReturnStatus status : ReturnStatus.values()) {
            byStatus.put(status.name(), 0L);
        }
        long refunds = 0;
        for (var row : returns.summarize()) {
            byStatus.put(row.getStatus(), row.getTotal());
            if (ReturnStatus.REFUNDED.name().equals(row.getStatus())) {
                refunds = row.getAmount();
            }
        }
        long active = byStatus.get("PENDING") + byStatus.get("IN_TRANSIT") + byStatus.get("RECEIVED");
        return new ReturnStatsResponse(active, byStatus.get("RECEIVED"), refunds, byStatus);
    }

    public ReturnResponse move(String id, ReturnStatus target) {
        ReturnRequest request = returns.findForUpdate(id).orElseThrow(() -> ApplicationErrors.RETURN_NOT_FOUND);
        boolean nothingToRefund = target == ReturnStatus.REFUNDED && request.getRefundAmount() == 0;
        if (!ReturnStatus.valueOf(request.getStatus()).canMoveTo(target) || nothingToRefund) {
            throw ApplicationErrors.RETURN_STATUS_INVALID;
        }
        request.setStatus(target.name());
        if (target == ReturnStatus.RESTOCKED) {
            orderRollback.restoreStock(request.getOrder());
        }
        if (target == ReturnStatus.REFUNDED) {
            paymentRepository.findByOrderIdAndDeletedFalseOrderByCreatedAtDescIdDesc(request.getOrder().getId())
                    .stream().filter(p -> Set.of("PAID", "REFUND_PENDING").contains(p.getStatus()))
                    .forEach(p -> p.setStatus("REFUNDED"));
        }
        return ReturnResponse.of(request);
    }
}
