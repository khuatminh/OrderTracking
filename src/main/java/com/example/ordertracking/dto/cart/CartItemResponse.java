package com.example.ordertracking.dto.cart;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CartItemResponse {
    private String id;
    private String productId;
    private String productVariantId;
    private String productName;
    private String variantName;
    private String sku;
    private String thumbnail;
    private int quantity;
    private long unitPrice;
    private long lineTotal;
    private long stockQuantity;
    private String stockStatus;
    private boolean available;
}
