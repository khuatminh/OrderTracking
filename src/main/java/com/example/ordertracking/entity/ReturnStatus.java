package com.example.ordertracking.entity;

import java.util.Set;

public enum ReturnStatus {
    PENDING, IN_TRANSIT, RECEIVED, RESTOCKED, REFUNDED, REJECTED;

    public boolean canMoveTo(ReturnStatus target) {
        return switch (this) {
            case PENDING -> Set.of(IN_TRANSIT, RECEIVED, REJECTED).contains(target);
            case IN_TRANSIT -> target == RECEIVED;
            case RECEIVED -> target == RESTOCKED;
            case RESTOCKED -> target == REFUNDED;
            case REFUNDED, REJECTED -> false;
        };
    }
}
