package com.example.ordertracking.service;

import com.example.ordertracking.entity.User;

import java.time.LocalDateTime;

/** Gửi mã đặt lại mật khẩu cho người dùng. Bản thật sẽ gửi email; hiện chỉ có bản ghi log để dev. */
public interface PasswordResetNotifier {
    void send(User user, String rawToken, LocalDateTime expiresAt);
}
