package com.example.ordertracking.controller;

import com.example.ordertracking.dto.BaseResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import com.example.ordertracking.entity.Product;
import com.example.ordertracking.exception.ApplicationErrors;
import com.example.ordertracking.repository.ProductRepository;
import com.example.ordertracking.service.DeliveryProofStorage;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.transaction.annotation.Transactional;

@RestController
@RequiredArgsConstructor
public class AdminProductExtraController {
    private final ProductRepository products;
    private final DeliveryProofStorage storage;

    @PostMapping(value = "/api/admin/uploads", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public BaseResponse<Map<String, String>> upload(@RequestPart("file") MultipartFile file) {
        return BaseResponse.ofSuccess(Map.of("url", storage.saveProductImage(file)));
    }

    /** Xóa mềm: đơn cũ vẫn hiển thị được sản phẩm, SKU vẫn bị giữ. */
    @DeleteMapping("/api/admin/products/{id}")
    @Transactional
    public BaseResponse<Map<String, String>> delete(@PathVariable String id) {
        Product product = products.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> ApplicationErrors.PRODUCT_NOT_FOUND);
        product.setDeleted(true);
        product.getProductVariants().forEach(v -> v.setDeleted(true));
        return BaseResponse.ofSuccess(Map.of("id", id));
    }
}
