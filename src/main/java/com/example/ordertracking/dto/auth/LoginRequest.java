package com.example.ordertracking.dto.auth;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class LoginRequest {
    @NotBlank(message = "Vui lòng nhập email hoặc số điện thoại")
    private String login;

    @NotBlank(message = "Vui lòng nhập mật khẩu")
    private String password;

    private AccountRole role;

    public enum AccountRole { USER, SHIPPER, ADMIN }
}
