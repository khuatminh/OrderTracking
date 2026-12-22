package com.example.ordertracking.controller;

import com.example.ordertracking.dto.BaseResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import com.example.ordertracking.entity.User;
import com.example.ordertracking.exception.ApplicationErrors;
import com.example.ordertracking.repository.UserRepository;
import com.example.ordertracking.security.SecurityUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

@RestController
@RequiredArgsConstructor
public class PasswordController {
    private final UserRepository users;
    private final PasswordEncoder encoder;

    public record ChangePassword(@NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 72, message = "Mật khẩu 8-72 ký tự")
            @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).*$", message = "Mật khẩu phải có cả chữ và số")
            String newPassword) {
    }

    @PutMapping("/api/auth/password")
    @Transactional
    public BaseResponse<Map<String, String>> change(@Valid @RequestBody ChangePassword body) {
        User user = users.findByUsername(SecurityUtils.getCurrentUsername());
        if (!encoder.matches(body.currentPassword(), user.getPasswordHash())) {
            throw ApplicationErrors.PASSWORD_WRONG;
        }
        user.setPasswordHash(encoder.encode(body.newPassword()));
        return BaseResponse.ofSuccess(Map.of("message", "Đã đổi mật khẩu"));
    }
}
