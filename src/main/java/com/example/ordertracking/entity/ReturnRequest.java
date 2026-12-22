package com.example.ordertracking.entity;

import lombok.Getter;
import lombok.Setter;
import jakarta.persistence.*;

@Getter
@Setter
@Entity
@Table(name = "return_requests")
public class ReturnRequest extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(length = 36)
    private String id;
    /** unique: mỗi đơn chỉ có một yêu cầu trả hàng, kể cả khi bấm hai lần cùng lúc. */
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, unique = true)
    private Order order;
    @Column(nullable = false, length = 30)
    private String origin;
    @Column(nullable = false, length = 500)
    private String reason;
    @Column(nullable = false, length = 30)
    private String status;
    @Column(name = "refund_amount", nullable = false)
    private Long refundAmount;
}
