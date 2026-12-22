package com.example.ordertracking.dto.product;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Body cho sửa sản phẩm: giống thêm mới, kèm version FE nhận được khi mở form. */
@Getter
@Setter
@NoArgsConstructor
public class ProductUpdateRequest extends ProductRequest {
    @NotNull(message = "Thiếu version của sản phẩm, vui lòng tải lại trang")
    private Long version;
}
