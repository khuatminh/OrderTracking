package com.example.ordertracking.service;

import com.example.ordertracking.entity.*;
import com.example.ordertracking.repository.OrderNotificationRepository;
import com.example.ordertracking.repository.OrderRepository;
import java.time.LocalDateTime;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Gửi email bất đồng bộ: API đổi trạng thái không phải chờ SMTP. */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderNotificationJob {
    private static final Map<OrderStatus, String> SUBJECTS = Map.of(
            OrderStatus.SHIPPING, "Đơn hàng của bạn đang trên đường giao",
            OrderStatus.DELIVERED, "Cảm ơn bạn đã mua hàng");

    private final OrderRepository orders;
    private final OrderNotificationRepository notifications;
    private final Mailer mailer;

    @Scheduled(fixedDelayString = "${app.mail.job-delay-ms:30000}")
    public void send() {
        // Chỉ xét 24h gần nhất để bật SMTP không làm gửi lại cả lịch sử đơn.
        LocalDateTime since = LocalDateTime.now().minusDays(1);
        SUBJECTS.forEach((status, subject) -> {
            for (Order order : orders.findUnnotified(status.name(), since)) {
                try {
                    mailer.send(order.getUser().getEmail(), subject,
                            "Chào " + order.getRecipientName() + ",\n\n" + subject + ".\nMã đơn: " + order.getId());
                    OrderNotification sent = new OrderNotification();
                    sent.setOrder(order);
                    sent.setType(status.name());
                    notifications.save(sent);
                } catch (RuntimeException e) {
                    log.warn("Gửi email đơn {} thất bại, sẽ thử lại", order.getId(), e);
                }
            }
        });
    }
}
