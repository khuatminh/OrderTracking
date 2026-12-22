package com.example.ordertracking.mapper;

import com.example.ordertracking.dto.cart.CartItemResponse;
import com.example.ordertracking.entity.CartItem;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING,
        unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface CartItemMapper {

    @Mapping(target = "productId", source = "item.productVariant.product.id")
    @Mapping(target = "productVariantId", source = "item.productVariant.id")
    @Mapping(target = "productName", source = "item.productVariant.product.name")
    @Mapping(target = "variantName", source = "item.productVariant.name")
    @Mapping(target = "sku", source = "item.productVariant.sku")
    @Mapping(target = "thumbnail", source = "item.productVariant.product.productThumb")
    @Mapping(target = "unitPrice", source = "item.productVariant.price")
    CartItemResponse toResponse(CartItem item, long lineTotal, long stockQuantity,
            String stockStatus, boolean available);
}
