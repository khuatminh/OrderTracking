package com.example.ordertracking.dto.cart;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CartSelectionRequest {

    @NotNull(message = "Vui lòng gửi danh sách sản phẩm được chọn")
    private List<@NotBlank(message = "ID sản phẩm trong giỏ không được để trống") String> itemIds;
}
