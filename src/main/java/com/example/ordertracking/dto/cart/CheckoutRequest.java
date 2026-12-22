package com.example.ordertracking.dto.cart;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutRequest {
    @NotBlank(message = "Tên người nhận không được để trống")
    @Size(max = 300, message = "Tên người nhận tối đa 300 ký tự")
    private String recipientName;
    @NotBlank(message = "Số điện thoại không được để trống")
    @Size(max = 20, message = "Số điện thoại tối đa 20 ký tự")
    private String recipientPhone;
    @NotBlank(message = "Địa chỉ giao hàng không được để trống")
    @Size(max = 500, message = "Địa chỉ giao hàng tối đa 500 ký tự")
    private String shippingAddress;

    @NotEmpty(message = "Vui lòng chọn ít nhất một sản phẩm để thanh toán")
    private List<@NotBlank(message = "ID sản phẩm trong giỏ không được để trống") String> itemIds;

    /** Bỏ trống = COD. */
    private com.example.ordertracking.entity.PaymentMethod paymentMethod;
}
