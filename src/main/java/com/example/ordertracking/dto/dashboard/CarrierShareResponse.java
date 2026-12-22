package com.example.ordertracking.dto.dashboard;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** Một dòng "Carrier Distribution". */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CarrierShareResponse {
    private String carrierId;
    private String carrierName;
    private long shipments;
    private long failedShipments;
    /** % số shipment của carrier trên tổng shipment, 1 chữ số thập phân. */
    private BigDecimal percent;
}
