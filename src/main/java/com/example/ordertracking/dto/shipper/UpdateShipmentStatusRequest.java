package com.example.ordertracking.dto.shipper;

import com.example.ordertracking.entity.ShipmentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UpdateShipmentStatusRequest {
    @NotNull(message = "Vui lòng chọn trạng thái")
    private ShipmentStatus status;

    @Size(max = 500, message = "Vị trí tối đa 500 ký tự")
    private String location;

    @Size(max = 500, message = "Ghi chú tối đa 500 ký tự")
    private String note;
}
