package com.example.ordertracking.dto.auth;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;

/** Thông tin tài khoản trả về sau khi đăng ký; không bao giờ có mật khẩu/hash. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AccountResponse {
    private String id;
    private String username;
    private String name;
    private String email;
    private String phone;
    private LocalDate dob;
    private List<String> roles;
}
