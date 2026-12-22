package com.example.ordertracking.service;

import com.example.ordertracking.dto.auth.AccountResponse;
import com.example.ordertracking.dto.auth.ForgotPasswordRequest;
import com.example.ordertracking.dto.auth.LoginRequest;
import com.example.ordertracking.dto.auth.LoginResponse;
import com.example.ordertracking.dto.auth.RegisterRequest;
import com.example.ordertracking.dto.auth.ResetPasswordRequest;

public interface AuthService {
    AccountResponse register(RegisterRequest request);

    LoginResponse login(LoginRequest request);

    void forgotPassword(ForgotPasswordRequest request);

    void resetPassword(ResetPasswordRequest request);
}
