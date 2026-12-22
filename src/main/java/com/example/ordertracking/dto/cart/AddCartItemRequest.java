package com.example.ordertracking.dto.cart;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class AddCartItemRequest {
    /** ID biến thể (size/màu) đang chọn trên trang chi tiết sản phẩm. */
    @NotBlank(message = "Vui lòng chọn phiên bản sản phẩm")
    private String productVariantId;

    @NotNull(message = "Số lượng không được để trống")
    @Min(value = 1, message = "Số lượng phải lớn hơn 0")
    @Max(value = 10000, message = "Số lượng tối đa là 10000")
    private Integer quantity;
}
