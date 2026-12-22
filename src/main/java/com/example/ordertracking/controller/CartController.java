package com.example.ordertracking.controller;

import com.example.ordertracking.dto.BaseResponse;
import com.example.ordertracking.dto.cart.AddCartItemRequest;
import com.example.ordertracking.dto.cart.CartResponse;
import com.example.ordertracking.dto.cart.CartSelectionRequest;
import com.example.ordertracking.dto.cart.CheckoutRequest;
import com.example.ordertracking.dto.cart.OrderResponse;
import com.example.ordertracking.dto.cart.UpdateQuantityRequest;
import com.example.ordertracking.service.CartService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/cart")
public class CartController {
    private final CartService cartService;

    @GetMapping
    public ResponseEntity<BaseResponse<CartResponse>> getCart() {
        CartResponse data = cartService.getCart();
        return ResponseEntity.ok(BaseResponse.ofSuccess(data));
    }

    /** Nút "Thêm vào giỏ hàng" trên trang chi tiết sản phẩm. Trả về giỏ đã tính lại. */
    @PostMapping("/items")
    public ResponseEntity<BaseResponse<CartResponse>> addItem(@Valid @RequestBody AddCartItemRequest request) {
        return ResponseEntity.ok(BaseResponse.ofSuccess(cartService.addItem(request)));
    }

    @PatchMapping("/items/{itemId}")
    public ResponseEntity<BaseResponse<CartResponse>> updateQuantity(
            @PathVariable String itemId,
            @Valid @RequestBody UpdateQuantityRequest request) {
        CartResponse data = cartService.updateQuantity(itemId, request.getQuantity());
        return ResponseEntity.ok(BaseResponse.ofSuccess(data));
    }

    @DeleteMapping("/items/{itemId}")
    public ResponseEntity<BaseResponse<CartResponse>> removeItem(@PathVariable String itemId) {
        CartResponse data = cartService.removeItem(itemId);
        return ResponseEntity.ok(BaseResponse.ofSuccess(data));
    }

    @PostMapping("/calculate")
    public ResponseEntity<BaseResponse<CartResponse>> calculate(@Valid @RequestBody CartSelectionRequest request) {
        CartResponse data = cartService.calculate(request);
        return ResponseEntity.ok(BaseResponse.ofSuccess(data));
    }

    @PostMapping("/validate")
    public ResponseEntity<BaseResponse<CartResponse>> validateInventory(@Valid @RequestBody(required = false) CartSelectionRequest request) {
        CartResponse data = request == null ? cartService.getCart() : cartService.calculate(request);
        return ResponseEntity.ok(BaseResponse.ofSuccess(data));
    }

    @PostMapping("/checkout")
    public ResponseEntity<BaseResponse<OrderResponse>> checkout(@Valid @RequestBody CheckoutRequest request) {
        OrderResponse data = cartService.checkout(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(BaseResponse.ofCreated(data));
    }
}
