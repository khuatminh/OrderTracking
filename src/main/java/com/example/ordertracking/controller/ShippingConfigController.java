package com.example.ordertracking.controller;

import com.example.ordertracking.dto.BaseResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import com.example.ordertracking.entity.*;
import com.example.ordertracking.exception.ApplicationErrors;
import com.example.ordertracking.repository.CarrierRepository;
import com.example.ordertracking.repository.PaymentMethodSettingRepository;
import org.springframework.transaction.annotation.Transactional;

@RestController
@RequiredArgsConstructor
@Transactional
public class ShippingConfigController {
    private final CarrierRepository carriers;
    private final PaymentMethodSettingRepository settings;

    public record CarrierItem(String id, String name, String code, String phoneNumber, boolean active) {
        static CarrierItem of(Carrier c) {
            return new CarrierItem(c.getId(), c.getName(), c.getCode(), c.getPhoneNumber(), c.getIsActive());
        }
    }

    public record CarrierBody(@NotBlank @Size(max = 200) String name, @NotBlank @Size(max = 50) String code,
            @Size(max = 20) String phoneNumber) {
    }

    public record ActiveBody(@NotNull Boolean active) {
    }

    public record EnabledBody(@NotNull Boolean enabled) {
    }

    public record MethodItem(PaymentMethod code, boolean enabled) {
    }

    @GetMapping("/api/admin/carriers")
    public BaseResponse<List<CarrierItem>> list() {
        return BaseResponse.ofSuccess(carriers.findByDeletedFalseOrderByCreatedAtAscIdAsc().stream()
                .map(CarrierItem::of).toList());
    }

    @PostMapping("/api/admin/carriers")
    public ResponseEntity<BaseResponse<CarrierItem>> create(@Valid @RequestBody CarrierBody body) {
        if (carriers.existsByCodeIgnoreCase(body.code().trim())) {
            throw ApplicationErrors.CARRIER_EXISTS;
        }
        Carrier carrier = new Carrier();
        carrier.setName(body.name().trim());
        carrier.setCode(body.code().trim().toUpperCase(Locale.ROOT));
        carrier.setPhoneNumber(body.phoneNumber());
        carrier.setIsActive(true);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.ofCreated(CarrierItem.of(carriers.save(carrier))));
    }

    @PatchMapping("/api/admin/carriers/{id}")
    public BaseResponse<CarrierItem> setActive(@PathVariable String id, @Valid @RequestBody ActiveBody body) {
        Carrier carrier = carriers.findById(id).filter(c -> !c.getDeleted())
                .orElseThrow(() -> ApplicationErrors.CARRIER_NOT_FOUND);
        carrier.setIsActive(body.active());
        return BaseResponse.ofSuccess(CarrierItem.of(carrier));
    }

    @GetMapping("/api/payment-methods")
    public BaseResponse<List<MethodItem>> methods() {
        return BaseResponse.ofSuccess(Arrays.stream(PaymentMethod.values())
                .map(m -> new MethodItem(m, settings.findByCode(m.name())
                        .map(PaymentMethodSetting::getEnabled).orElse(true)))
                .toList());
    }

    @PatchMapping("/api/admin/payment-methods/{code}")
    public BaseResponse<MethodItem> setEnabled(@PathVariable PaymentMethod code, @Valid @RequestBody EnabledBody body) {
        PaymentMethodSetting setting = settings.findByCode(code.name()).orElseGet(PaymentMethodSetting::new);
        setting.setCode(code.name());
        setting.setEnabled(body.enabled());
        settings.save(setting);
        return BaseResponse.ofSuccess(new MethodItem(code, body.enabled()));
    }
}
