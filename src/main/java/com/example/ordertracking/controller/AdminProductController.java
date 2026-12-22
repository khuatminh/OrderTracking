package com.example.ordertracking.controller;

import com.example.ordertracking.dto.BaseResponse;
import com.example.ordertracking.dto.PageResponse;
import com.example.ordertracking.dto.product.*;
import com.example.ordertracking.service.ProductAdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.apache.coyote.Response;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/products")
public class AdminProductController {
    private final ProductAdminService productAdminService;

    @PostMapping
    public ResponseEntity<BaseResponse<ProductDetailResponse>> create(@Valid @RequestBody ProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(BaseResponse.ofCreated(productAdminService.create(request)));
    }


    @GetMapping("/stats")
    public ResponseEntity<BaseResponse<ProductStatsResponse>> stats() {
        return ResponseEntity.ok(BaseResponse.ofSuccess(productAdminService.getStats()));
    }

    @GetMapping
    public ResponseEntity<BaseResponse<PageResponse<ProductSummaryResponse>>> list(
            @RequestParam(required = false) String categoryId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(BaseResponse.ofSuccess(productAdminService.list(categoryId, page, size)));
    }

    @GetMapping("/search")
    public ResponseEntity<BaseResponse<PageResponse<ProductSummaryResponse>>> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(BaseResponse.ofSuccess(productAdminService.search(keyword, page, size)));
    }

    @GetMapping("/{productId}")
    public ResponseEntity<BaseResponse<ProductDetailResponse>> detail(@PathVariable String productId) {
        return ResponseEntity.ok(BaseResponse.ofSuccess(productAdminService.getDetail(productId)));
    }

    @PutMapping("/{productId}")
    public ResponseEntity<BaseResponse<ProductDetailResponse>> update(
            @PathVariable String productId, @Valid @RequestBody ProductUpdateRequest request) {
        return ResponseEntity.ok(BaseResponse.ofSuccess(productAdminService.update(productId, request)));
    }
    @GetMapping("/export-csv")
    public ResponseEntity<byte[]> exportCsv(@RequestParam(required = false) String categoryId,
                                            @RequestParam(required = false) String keyword,
                                            @RequestParam(required = false) StockStatus stockStatus) {
        byte[] file = productAdminService.exportCsv(categoryId, keyword, stockStatus);
        String fileName = "products-" + LocalDate.now() + ".csv";
        return ResponseEntity.ok()
                .contentType(
                        MediaType.parseMediaType("text/csv; charset=UTF-8")
                )
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(fileName)
                                .build()
                                .toString()
                )
                .contentLength(file.length)
                .body(file);
    }

}
