package com.example.ordertracking.service.impl;

import com.example.ordertracking.dto.PageResponse;
import com.example.ordertracking.dto.product.*;
import com.example.ordertracking.entity.Category;
import com.example.ordertracking.entity.Inventory;
import com.example.ordertracking.entity.Product;
import com.example.ordertracking.entity.ProductImage;
import com.example.ordertracking.entity.ProductVariant;
import com.example.ordertracking.exception.ApplicationErrors;
import com.example.ordertracking.repository.CategoryRepository;
import com.example.ordertracking.repository.InventoryRepository;
import com.example.ordertracking.repository.ProductRepository;
import com.example.ordertracking.repository.ProductVariantRepository;
import com.example.ordertracking.service.ProductAdminService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.*;
import lombok.RequiredArgsConstructor;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.swing.text.html.parser.Entity;
import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor

public class ProductAdminServiceImpl implements ProductAdminService {
    public static final int LOW_STOCK_THRESHOLD = 10;
    private static final int MAX_PAGE_SIZE = 100;

    private final ProductRepository productRepository;
    private final ProductVariantRepository variantRepository;
    private final InventoryRepository inventoryRepository;
    private final CategoryRepository categoryRepository;
    private final EntityManager entityManager;

    @Override
    @Transactional(readOnly = true)
    public byte[] exportCsv(String categoryId, String keyword, StockStatus stockStatus) {
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader(
                        "Mã sản phẩm",
                        "Tên sản phẩm",
                        "SKU",
                        "Danh mục",
                        "Giá",
                        "Tồn kho",
                        "Trạng thái"
                )
                .get();

        StringWriter output = new StringWriter();
        output.write('\uFEFF');

        try (CSVPrinter printer = new CSVPrinter(output, format)) {
            int page = 0;
            while (true) {
                PageResponse<ProductSummaryResponse> result = filter(
                        categoryId, keyword, stockStatus, page, 100
                );
                for (var product : result.getItems()) {
                    printer.printRecord(
                            excelText(product.getId()),
                            excelText(product.getName()),
                            excelText(product.getSku()),
                            excelText(product.getCategoryName()),
                            product.getPrice(),
                            product.getStock(),
                            excelText(product.getStockStatus())
                    );
                }

                if (++page >= result.getTotalPages()) {
                    break;
                }
            }
            printer.flush();

            return output.toString().getBytes(StandardCharsets.UTF_8);

        } catch (IOException exception) {
            throw new UncheckedIOException(
                    "Không thể tạo file CSV", exception
            );
        }
    }

    private static String excelText(String value) {
        if (value == null) {
            return "";
        }

        String trimmed = value.stripLeading();

        if ((!trimmed.isEmpty()
                && "=+-@".indexOf(trimmed.charAt(0)) >= 0)
                || value.startsWith("\t")
                || value.startsWith("\r")
                || value.startsWith("\n")) {
            return "'" + value;
        }

        return value;
    }

    @Override
    public PageResponse<ProductSummaryResponse> filter(String categoryId, String keyword, StockStatus stockStatus, int page, int size) {
        Pageable pageable = pageable(page, size);
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Product>  query = cb.createQuery(Product.class);
        Root<Product> root = query.from(Product.class);

        root.fetch("category");
        query.select(root).distinct(true).where(buildPredicates(cb, query, root, categoryId, keyword, stockStatus))
                .orderBy(cb.desc(root.get("createdAt")), cb.asc(root.get("id")));
        List<Product> products= entityManager.createQuery(query).setFirstResult(Math.toIntExact(pageable.getOffset()))
                .setMaxResults(pageable.getPageSize())
                .getResultList();

        CriteriaQuery<Long> countQuery = cb.createQuery(Long.class);
        Root<Product> countRoot = countQuery.from(Product.class);
        countQuery.select(cb.countDistinct(countRoot.get("id"))).
                where(buildPredicates(cb, countQuery, countRoot, categoryId, keyword, stockStatus));
        Long total = entityManager.createQuery(countQuery).getSingleResult();

        return toSummaryPage(new PageImpl<>(products, pageable, total));


    }

    private Predicate[] buildPredicates(
            CriteriaBuilder cb,
            CriteriaQuery<?> query,
            Root<Product> root,
            String categoryId,
            String keyword,
            StockStatus stockStatus) {

        List<Predicate> predicates = new ArrayList<>();

        predicates.add(cb.isFalse(root.get("deleted")));

        if (StringUtils.hasText(categoryId)) {
            predicates.add(cb.equal(
                    root.get("category").get("id"),
                    categoryId.trim()
            ));
        }

        if (StringUtils.hasText(keyword)) {
            var variant = root.join("productVariants", JoinType.LEFT);

            String pattern = "%" + keyword.trim()
                    .toLowerCase(Locale.ROOT)
                    .replace("!", "!!")
                    .replace("%", "!%")
                    .replace("_", "!_") + "%";

            predicates.add(cb.or(
                    cb.like(
                            cb.lower(root.<String>get("name")),
                            pattern,
                            '!'
                    ),
                    cb.and(
                            cb.isFalse(variant.get("deleted")),
                            cb.like(
                                    cb.lower(variant.<String>get("sku")),
                                    pattern,
                                    '!'
                            )
                    )
            ));
        }

        if (stockStatus != null) {
            Subquery<Long> stockQuery = query.subquery(Long.class);
            Root<Inventory> inventory = stockQuery.from(Inventory.class);
            var variant = inventory.join("productVariant");

            stockQuery.select(cb.coalesce(
                    cb.sumAsLong(inventory.<Integer>get("quantityInStock")),
                    0L
            )).where(
                    cb.equal(variant.get("product"), root),
                    cb.isFalse(variant.get("deleted")),
                    cb.isFalse(inventory.get("deleted"))
            );

            if (stockStatus == StockStatus.OUT_OF_STOCK) {
                predicates.add(cb.lessThanOrEqualTo(stockQuery, 0L));
            } else if (stockStatus == StockStatus.LOW_STOCK) {
                predicates.add(cb.between(
                        stockQuery, 1L, (long) LOW_STOCK_THRESHOLD
                ));
            } else {
                predicates.add(cb.greaterThan(
                        stockQuery, (long) LOW_STOCK_THRESHOLD
                ));
            }
        }

        return predicates.toArray(new Predicate[0]);
    }
    @Override
    @Transactional
    public ProductDetailResponse create(ProductRequest request) {
        String sku = request.getSku().trim();
        if (variantRepository.existsBySkuIgnoreCaseAndDeletedFalse(sku)) {
            throw ApplicationErrors.PRODUCT_SKU_EXISTS;
        }
        Category category = categoryRepository.findByIdAndDeletedFalse(request.getCategoryId())
                .orElseThrow(() -> ApplicationErrors.CATEGORY_NOT_FOUND);

        Product product = new Product();
        applyProductFields(product, request, category);
        productRepository.save(product);

        ProductVariant variant = new ProductVariant();
        variant.setProduct(product);
        applyVariantFields(variant, request, sku);
        saveVariantCheckingSku(variant);

        Inventory inventory = new Inventory();
        inventory.setProductVariant(variant);
        inventory.setQuantityInStock(request.getStock());
        inventoryRepository.save(inventory);

        return toDetail(product, List.of(variant), Map.of(variant.getId(), (long) request.getStock()));
    }

    @Override
    @Transactional(readOnly = true)
    public ProductStatsResponse getStats() {
        long totalProducts = productRepository.countByDeletedFalse();
        long totalStock = 0;
        long inStock = 0;
        long lowStock = 0;
        for (Object[] row : productRepository.sumStockPerProduct()) {
            long stock = ((Number) row[1]).longValue();
            totalStock += stock;
            if (stock > 0) {
                inStock++;
                if (stock <= LOW_STOCK_THRESHOLD) {
                    lowStock++;
                }
            }
        }
        long outOfStock = totalProducts - inStock;
        return new ProductStatsResponse(productRepository.sumInventoryValue(), totalProducts, totalStock,
                lowStock, outOfStock, LOW_STOCK_THRESHOLD, "VND");
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ProductSummaryResponse> list(String categoryId, int page, int size) {
        Pageable pageable = pageable(page, size);
        Page<Product> products = StringUtils.hasText(categoryId)
                ? productRepository.findByCategoryIdAndDeletedFalse(categoryId, pageable)
                : productRepository.findByDeletedFalse(pageable);
        return toSummaryPage(products);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ProductSummaryResponse> search(String keyword, int page, int size) {
        if (!StringUtils.hasText(keyword)) {
            throw ApplicationErrors.SEARCH_KEYWORD_REQUIRED;
        }
        String normalized = keyword.trim().toLowerCase(Locale.ROOT);
        return toSummaryPage(productRepository.search(normalized, pageable(page, size)));
    }



    @Override
    @Transactional(readOnly = true)
    public ProductDetailResponse getDetail(String productId) {
        Product product = productRepository.findByIdAndDeletedFalse(productId)
                .orElseThrow(() -> ApplicationErrors.PRODUCT_NOT_FOUND);
        List<ProductVariant> variants = variantRepository
                .findByProductIdInAndDeletedFalseOrderByCreatedAtAscIdAsc(List.of(product.getId()));
        return toDetail(product, variants, stockByVariant(variants));
    }

    @Override
    @Transactional
    public ProductDetailResponse update(String productId, ProductUpdateRequest request) {
        Product product = productRepository.findByIdAndDeletedFalse(productId)
                .orElseThrow(() -> ApplicationErrors.PRODUCT_NOT_FOUND);
        // Form được mở từ version cũ: đã có người lưu sau thời điểm đó -> không cho ghi đè.
        if (!product.getVersion().equals(request.getVersion())) {
            throw ApplicationErrors.DATA_VERSION_CONFLICT;
        }
        Category category = categoryRepository.findByIdAndDeletedFalse(request.getCategoryId())
                .orElseThrow(() -> ApplicationErrors.CATEGORY_NOT_FOUND);
        List<ProductVariant> variants = new ArrayList<>(variantRepository
                .findByProductIdInAndDeletedFalseOrderByCreatedAtAscIdAsc(List.of(product.getId())));

        String sku = request.getSku().trim();
        ProductVariant primary = variants.isEmpty() ? null : variants.get(0);
        boolean skuTaken = primary == null
                ? variantRepository.existsBySkuIgnoreCaseAndDeletedFalse(sku)
                : variantRepository.existsBySkuIgnoreCaseAndDeletedFalseAndIdNot(sku, primary.getId());
        if (skuTaken) {
            throw ApplicationErrors.PRODUCT_SKU_EXISTS;
        }

        applyProductFields(product, request, category);
        // Form có thể chỉ đổi giá/SKU/tồn kho (bảng khác), khi đó dòng products không đổi và Hibernate không tăng version.
        // Gán updatedAt để dòng products luôn được UPDATE: version tăng 1 và DB kiểm tra "where version = ?".
        product.setUpdatedAt(LocalDateTime.now());
        if (primary == null) {
            primary = new ProductVariant();
            primary.setProduct(product);
            variants.add(primary);
        }
        applyVariantFields(primary, request, sku);
        saveVariantCheckingSku(primary);
        setVariantStock(primary, request.getStock());

        return toDetail(product, variants, stockByVariant(variants));
    }

    private static Pageable pageable(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id")));
    }

    private PageResponse<ProductSummaryResponse> toSummaryPage(Page<Product> products) {
        if (products.isEmpty()) {
            return PageResponse.of(products, List.of());
        }

        List<String> productIds = new ArrayList<>();
        for (Product product : products.getContent()) {
            productIds.add(product.getId());
        }

        List<ProductVariant> variants = variantRepository.findByProductIdInAndDeletedFalseOrderByCreatedAtAscIdAsc(productIds);
        Map<String, Long> stock = stockByVariant(variants);

        Map<String, List<ProductVariant>> variantsByProduct = new HashMap<>();
        for (ProductVariant variant : variants) {
            String productId = variant.getProduct().getId();
            List<ProductVariant> list = variantsByProduct.get(productId);
            if (list == null) {
                list = new ArrayList<>();
                variantsByProduct.put(productId, list);
            }
            list.add(variant);
        }

        List<ProductSummaryResponse> items = new ArrayList<>();
        for (Product product : products.getContent()) {
            List<ProductVariant> own = variantsByProduct.get(product.getId());
            if (own == null) {
                own = new ArrayList<>();
            }
            ProductVariant primary = own.isEmpty() ? null : own.get(0);

            long totalStock = 0;
            for (ProductVariant variant : own) {
                totalStock += stock.getOrDefault(variant.getId(), 0L);
            }

            items.add(new ProductSummaryResponse(product.getId(), product.getName(),
                    primary == null ? null : primary.getSku(),
                    product.getCategory().getId(), product.getCategory().getName(),
                    product.getProductThumb(),
                    primary == null ? 0 : primary.getPrice(),
                    totalStock, stockStatus(totalStock)));
        }
        return PageResponse.of(products, items);
    }

    private void setVariantStock(ProductVariant variant, int quantity) {
        List<Inventory> rows = variant.getId() == null ? List.of()
                : inventoryRepository.findByProductVariantIdInAndDeletedFalseOrderByIdAsc(List.of(variant.getId()));
        if (rows.isEmpty()) {
            Inventory inventory = new Inventory();
            inventory.setProductVariant(variant);
            inventory.setQuantityInStock(quantity);
            inventoryRepository.save(inventory);
            return;
        }
        rows.get(0).setQuantityInStock(quantity);
        for (int i = 1; i < rows.size(); i++) {
            rows.get(i).setDeleted(true);
        }
    }

    private Map<String, Long> stockByVariant(List<ProductVariant> variants) {
        Map<String, Long> stock = new HashMap<>();
        if (variants.isEmpty()) {
            return stock;
        }
        List<String> ids = new ArrayList<>();
        for (ProductVariant variant : variants) {
            ids.add(variant.getId());
        }

        for (Inventory inventory : inventoryRepository.findByProductVariantIdInAndDeletedFalseOrderByIdAsc(ids)) {
            String variantId = inventory.getProductVariant().getId();
            long current = stock.getOrDefault(variantId, 0L);
            stock.put(variantId, current + inventory.getQuantityInStock());
        }
        return stock;
    }

    private ProductDetailResponse toDetail(Product product, List<ProductVariant> variants, Map<String, Long> stock) {
        List<ProductVariantResponse> variantResponses = new ArrayList<>();
        long totalStock = 0;
        for (ProductVariant v : variants) {
            long variantStock = stock.getOrDefault(v.getId(), 0L);
            totalStock += variantStock;
            variantResponses.add(new ProductVariantResponse(v.getId(), v.getName(), v.getSku(),
                    v.getPrice(), v.getColor(), v.getSize(), variantStock));
        }
        ProductVariant primary = variants.isEmpty() ? null : variants.get(0);
        long primaryStock = primary == null ? 0 : stock.getOrDefault(primary.getId(), 0L);

        List<String> images = new ArrayList<>();
        for (ProductImage image : product.getProductImages()) {
            if (!Boolean.TRUE.equals(image.getDeleted())) {
                images.add(image.getImgUrl());
            }
        }
        return new ProductDetailResponse(product.getId(), product.getName(),
                primary == null ? null : primary.getSku(),
                product.getCategory().getId(), product.getCategory().getName(),
                primary == null ? 0 : primary.getPrice(),
                primaryStock, totalStock, stockStatus(totalStock),
                product.getDescription(), product.getProductThumb(), images,
                variantResponses,
                product.getCreatedAt(), product.getUpdatedAt(), product.getVersion());
    }

    private void applyProductFields(Product product, ProductRequest request, Category category) {
        product.setName(request.getName().trim());
        product.setCategory(category);
        product.setDescription(request.getDescription());
        product.setProductThumb(StringUtils.hasText(request.getThumbnail()) ? request.getThumbnail().trim() : null);
    }

    private void applyVariantFields(ProductVariant variant, ProductRequest request, String sku) {
        if (variant.getName() == null) {
            variant.setName("Mặc định");
        }
        variant.setSku(sku);
        variant.setPrice(request.getPrice());
    }

    private void saveVariantCheckingSku(ProductVariant variant) {
        try {
            variantRepository.saveAndFlush(variant);
        } catch (DataIntegrityViolationException exception) {
            throw ApplicationErrors.PRODUCT_SKU_EXISTS;
        }
    }

    static String stockStatus(long stock) {
        if (stock <= 0) {
            return "OUT_OF_STOCK";
        }
        return stock <= LOW_STOCK_THRESHOLD ? "LOW_STOCK" : "IN_STOCK";
    }


}
