package com.example.ordertracking.service;

import com.example.ordertracking.dto.shipper.PendingOrderResponse;
import com.example.ordertracking.dto.shipper.ShipmentResponse;
import com.example.ordertracking.dto.shipper.UpdateShipmentStatusRequest;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface ShipperService {
    List<PendingOrderResponse> pendingOrders();

    ShipmentResponse pickup(String orderId);

    List<ShipmentResponse> myShipments();

    ShipmentResponse updateStatus(String shipmentId, UpdateShipmentStatusRequest request);

    ShipmentResponse deliver(String shipmentId, MultipartFile photo, MultipartFile signature, String location);
}
