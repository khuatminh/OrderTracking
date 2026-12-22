package com.example.ordertracking.controller;

import com.example.ordertracking.dto.BaseResponse;
import com.example.ordertracking.dto.auth.AccountResponse;
import com.example.ordertracking.dto.auth.ForgotPasswordRequest;
import com.example.ordertracking.dto.auth.LoginRequest;
import com.example.ordertracking.dto.auth.LoginResponse;
import com.example.ordertracking.dto.auth.RegisterRequest;
import com.example.ordertracking.dto.auth.ResetPasswordRequest;
import com.example.ordertracking.security.SecurityUtils;
import com.example.ordertracking.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    @GetMapping("/me")
    public ResponseEntity<BaseResponse<Map<String, String>>> me() {
        Map<String, String> data = Map.of("username", SecurityUtils.getCurrentUsername());
        return ResponseEntity.ok(BaseResponse.ofSuccess(data));
    }

    @PostMapping("/register")
    public ResponseEntity<BaseResponse<AccountResponse>> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(BaseResponse.ofCreated(authService.register(request)));
    }

    @PostMapping("/login")
    public ResponseEntity<BaseResponse<LoginResponse>> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(BaseResponse.ofSuccess(authService.login(request)));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<BaseResponse<Map<String, String>>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request);
        return ResponseEntity.ok(BaseResponse.ofSuccess(Map.of("message",
                "Nếu email đã đăng ký, mã đặt lại mật khẩu sẽ được gửi tới email đó")));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<BaseResponse<Map<String, String>>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(BaseResponse.ofSuccess(Map.of("message", "Đã đặt lại mật khẩu")));
    }
}
