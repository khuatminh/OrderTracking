package com.example.ordertracking.controller;

import com.example.ordertracking.dto.BaseResponse;
import com.example.ordertracking.dto.shipper.PendingOrderResponse;
import com.example.ordertracking.dto.shipper.ShipmentResponse;
import com.example.ordertracking.dto.shipper.UpdateShipmentStatusRequest;
import com.example.ordertracking.service.ShipperService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/shipper")
public class ShipperController {
    private final ShipperService shipperService;

    @GetMapping("/orders/pending")
    public ResponseEntity<BaseResponse<List<PendingOrderResponse>>> pendingOrders() {
        return ResponseEntity.ok(BaseResponse.ofSuccess(shipperService.pendingOrders()));
    }

    @PostMapping("/orders/{orderId}/pickup")
    public ResponseEntity<BaseResponse<ShipmentResponse>> pickup(@PathVariable String orderId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.ofCreated(shipperService.pickup(orderId)));
    }

    @GetMapping("/shipments")
    public ResponseEntity<BaseResponse<List<ShipmentResponse>>> myShipments() {
        return ResponseEntity.ok(BaseResponse.ofSuccess(shipperService.myShipments()));
    }

    @PatchMapping("/shipments/{shipmentId}/status")
    public ResponseEntity<BaseResponse<ShipmentResponse>> updateStatus(
            @PathVariable String shipmentId, @Valid @RequestBody UpdateShipmentStatusRequest request) {
        return ResponseEntity.ok(BaseResponse.ofSuccess(shipperService.updateStatus(shipmentId, request)));
    }

    @PostMapping(value = "/shipments/{shipmentId}/deliver", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<BaseResponse<ShipmentResponse>> deliver(
            @PathVariable String shipmentId,
            @RequestPart(value = "photo", required = false) MultipartFile photo,
            @RequestPart(value = "signature", required = false) MultipartFile signature,
            @RequestParam(value = "location", required = false) String location) {
        return ResponseEntity.ok(BaseResponse.ofSuccess(shipperService.deliver(shipmentId, photo, signature, location)));
    }
}
