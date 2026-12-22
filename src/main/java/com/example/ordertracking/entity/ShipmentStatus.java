package com.example.ordertracking.entity;

import java.util.Set;

/** Trạng thái của một lần giao hàng. DELIVERED và FAILED là trạng thái kết thúc. */
public enum ShipmentStatus {
    PICKED_UP,
    IN_TRANSIT,
    AT_SORT_FACILITY,
    DELIVERED,
    FAILED;

    public static final Set<String> ACTIVE = Set.of(PICKED_UP.name(), IN_TRANSIT.name(), AT_SORT_FACILITY.name());

    public boolean canMoveTo(ShipmentStatus target) {
        return switch (this) {
            case PICKED_UP -> Set.of(IN_TRANSIT, DELIVERED, FAILED).contains(target);
            case IN_TRANSIT -> Set.of(AT_SORT_FACILITY, DELIVERED, FAILED).contains(target);
            case AT_SORT_FACILITY -> Set.of(IN_TRANSIT, DELIVERED, FAILED).contains(target);
            case DELIVERED, FAILED -> false;
        };
    }

    public static ShipmentStatus from(String value) {
        for (ShipmentStatus status : values()) {
            if (status.name().equals(value)) {
                return status;
            }
        }
        return null;
    }
}
