package com.example.ordertracking.controller;

import com.example.ordertracking.dto.BaseResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import com.example.ordertracking.entity.*;
import com.example.ordertracking.exception.ApplicationErrors;
import com.example.ordertracking.repository.OrderRepository;
import com.example.ordertracking.repository.PaymentRepository;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** Cổng thanh toán gọi khi khách trả tiền xong. Tin theo chữ ký HMAC-SHA256 của body, không theo đăng nhập. */
@RestController
@RequiredArgsConstructor
public class PaymentWebhookController {
    private final OrderRepository orders;
    private final PaymentRepository payments;
    private final JsonMapper jsonMapper;
    @Value("${app.payment.webhook-secret:}")
    private String secret;

    public record Event(String orderId, String transactionId, long amount) {
    }

    @PostMapping("/api/payments/webhook")
    @Transactional
    public BaseResponse<Map<String, String>> receive(@RequestBody byte[] body,
            @RequestHeader(value = "X-Signature", required = false) String signature) {
        if (secret.isBlank() || signature == null
                || !MessageDigest.isEqual(sign(secret, body).getBytes(), signature.getBytes())) {
            throw ApplicationErrors.WEBHOOK_SIGNATURE_INVALID;
        }
        Event event = jsonMapper.readValue(body, Event.class);
        Order order = orders.findForUpdate(event.orderId()).orElseThrow(() -> ApplicationErrors.ORDER_NOT_FOUND);
        Payment payment = payments.findByOrderIdAndDeletedFalseOrderByCreatedAtDescIdDesc(order.getId()).stream()
                .filter(p -> !"COD".equals(p.getPaymentMethod()) && p.getAmount() == event.amount())
                .findFirst().orElseThrow(() -> ApplicationErrors.WEBHOOK_PAYMENT_MISMATCH);
        if ("PENDING".equals(payment.getStatus())) {
            payment.setStatus("PAID");
            payment.setPaidAt(LocalDateTime.now());
            payment.setTransactionId(event.transactionId());
            if (OrderStatus.PENDING.name().equals(order.getStatus())) {
                order.setStatus(OrderStatus.CONFIRMED.name());
            }
        } else if (!"PAID".equals(payment.getStatus())) {
            throw ApplicationErrors.WEBHOOK_PAYMENT_MISMATCH;
        }
        return BaseResponse.ofSuccess(Map.of("status", payment.getStatus()));
    }

    static String sign(String secret, byte[] body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(body));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
