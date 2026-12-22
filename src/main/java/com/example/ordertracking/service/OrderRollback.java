package com.example.ordertracking.service;

import com.example.ordertracking.entity.Inventory;
import com.example.ordertracking.entity.Order;
import com.example.ordertracking.entity.OrderItem;
import com.example.ordertracking.entity.Payment;
import com.example.ordertracking.repository.InventoryRepository;
import com.example.ordertracking.repository.OrderItemRepository;
import com.example.ordertracking.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Hoàn tác phần checkout đã làm khi đơn không đi tiếp (admin từ chối, giao hàng thất bại):
 * cộng trả tồn kho và cập nhật payment. Phải gọi trong transaction của bước đổi trạng thái đơn.
 */
@Component
@RequiredArgsConstructor
public class OrderRollback {
    private final OrderItemRepository orderItemRepository;
    private final InventoryRepository inventoryRepository;
    private final PaymentRepository paymentRepository;

    public void rollback(Order order) {
        restoreStock(order);
        updatePayments(order);
    }

    /** Làm ngược lại bước trừ kho của checkout. */
    public void restoreStock(Order order) {
        Map<String, Integer> quantityByVariant = new LinkedHashMap<>();
        Map<String, OrderItem> sampleItem = new LinkedHashMap<>();
        for (OrderItem item : orderItemRepository.findByOrderIdAndDeletedFalseOrderByIdAsc(order.getId())) {
            String variantId = item.getProductVariant().getId();
            quantityByVariant.merge(variantId, item.getQuantity(), Integer::sum);
            sampleItem.putIfAbsent(variantId, item);
        }
        if (quantityByVariant.isEmpty()) {
            return;
        }

        // Khóa các dòng tồn kho giống checkout để không cộng/trừ đè lên nhau.
        Map<String, List<Inventory>> stock = new LinkedHashMap<>();
        for (Inventory inventory : inventoryRepository.findStockForUpdate(new ArrayList<>(quantityByVariant.keySet()))) {
            stock.computeIfAbsent(inventory.getProductVariant().getId(), id -> new ArrayList<>()).add(inventory);
        }

        for (Map.Entry<String, Integer> entry : quantityByVariant.entrySet()) {
            List<Inventory> rows = stock.get(entry.getKey());
            if (rows == null || rows.isEmpty()) {
                // Dòng tồn kho cũ đã bị xóa mềm: tạo dòng mới để hàng không bị mất.
                Inventory inventory = new Inventory();
                inventory.setProductVariant(sampleItem.get(entry.getKey()).getProductVariant());
                inventory.setQuantityInStock(entry.getValue());
                inventoryRepository.save(inventory);
            } else {
                // Checkout có thể trừ từ nhiều dòng; hoàn tất cả vào dòng đầu, tổng tồn vẫn đúng.
                Inventory first = rows.get(0);
                first.setQuantityInStock(first.getQuantityInStock() + entry.getValue());
            }
        }
    }

    /** Đơn đã chuyển khoản thì đánh dấu chờ hoàn tiền; chưa thanh toán thì hủy payment. */
    private void updatePayments(Order order) {
        for (Payment payment : paymentRepository.findByOrderIdAndDeletedFalseOrderByCreatedAtDescIdDesc(order.getId())) {
            if ("PAID".equals(payment.getStatus())) {
                payment.setStatus("REFUND_PENDING");
            } else if ("PENDING".equals(payment.getStatus())) {
                payment.setStatus("CANCELLED");
            }
        }
    }
}
