package com.example.ordertracking.entity;

import lombok.Getter;
import lombok.Setter;
import jakarta.persistence.*;

/** Chỉ lưu bật/tắt; danh sách phương thức cố định trong {@link PaymentMethod}. */
@Getter
@Setter
@Entity
@Table(name = "payment_methods")
public class PaymentMethodSetting extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(length = 36)
    private String id;
    @Column(nullable = false, length = 30, unique = true)
    private String code;
    @Column(nullable = false)
    private Boolean enabled;
}
