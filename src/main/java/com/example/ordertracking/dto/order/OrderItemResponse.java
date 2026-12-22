package com.example.ordertracking.dto.order;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OrderItemResponse {
    private String id;
    private String productId;
    private String productVariantId;
    private String productName;
    private String variantName;
    private String sku;
    private String thumbnail;
    private String color;
    private String size;
    private int quantity;
    private long unitPrice;
    private long lineTotal;
}
