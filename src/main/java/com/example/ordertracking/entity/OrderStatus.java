package com.example.ordertracking.entity;

import java.util.Set;


public enum OrderStatus {
    PENDING,
    CONFIRMED,
    REJECTED,
    SHIPPING,
    DELIVERED,
    CANCELLED;

    public Set<OrderStatus> nextStatuses() {
        return switch (this) {
            case PENDING -> Set.of(CONFIRMED, REJECTED, CANCELLED);
            case CONFIRMED -> Set.of(SHIPPING, CANCELLED);
            case SHIPPING -> Set.of(DELIVERED, CANCELLED);
            case REJECTED, DELIVERED, CANCELLED -> Set.of();
        };
    }

    public boolean canMoveTo(OrderStatus target) {
        return nextStatuses().contains(target);
    }

    public static OrderStatus from(String value) {
        for (OrderStatus status : values()) {
            if (status.name().equals(value)) {
                return status;
            }
        }
        return null;
    }
}
