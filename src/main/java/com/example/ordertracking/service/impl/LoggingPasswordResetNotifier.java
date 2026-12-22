package com.example.ordertracking.service.impl;

import com.example.ordertracking.entity.User;
import com.example.ordertracking.service.Mailer;
import com.example.ordertracking.service.PasswordResetNotifier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;


@Slf4j
@Component
public class LoggingPasswordResetNotifier implements PasswordResetNotifier {
    private final Mailer mailer;

    public LoggingPasswordResetNotifier(Mailer mailer) {
        this.mailer = mailer;
    }

    @Override
    public void send(User user, String rawToken, LocalDateTime expiresAt) {
        if (mailer.enabled()) {
            mailer.send(user.getEmail(), "Đặt lại mật khẩu",
                    "Mã đặt lại mật khẩu của bạn: " + rawToken + "\nHết hạn lúc " + expiresAt);
            return;
        }
        log.warn("[DEV] Mã đặt lại mật khẩu cho {}: {} (hết hạn {})", user.getEmail(), rawToken, expiresAt);
    }
}
