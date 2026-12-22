package com.example.ordertracking.entity;

import lombok.Getter;
import lombok.Setter;
import jakarta.persistence.*;

/** Đánh dấu email đã gửi để job không gửi lại. */
@Getter
@Setter
@Entity
@Table(name = "order_notifications", uniqueConstraints = @UniqueConstraint(columnNames = {"order_id", "type"}))
public class OrderNotification extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(length = 36)
    private String id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;
    @Column(nullable = false, length = 30)
    private String type;
}
