package com.example.ordertracking.product;

import com.example.ordertracking.entity.Category;
import com.example.ordertracking.entity.Inventory;
import com.example.ordertracking.entity.Product;
import com.example.ordertracking.entity.ProductVariant;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@ActiveProfiles("test")
@Transactional
class AdminProductApiTests {
    private static final RequestPostProcessor ADMIN = user("admin").roles("ADMIN");

    @Autowired WebApplicationContext context;
    @Autowired EntityManager em;
    MockMvc mvc;
    Category shoes;
    Category electronics;
    Product nike;
    Product sony;
    Product watch;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        shoes = category("Giày dép");
        electronics = category("Điện tử dân dụng");
        nike = product("Nike Air Max Velocity", shoes, "NK-AM-2024-RD", 2_450_000, 124);
        sony = product("Sony WH-1000XM5", electronics, "SNY-HDP-XM5-BLK", 8_900_000, 8);
        watch = product("Nordic Minimal Watch", shoes, "WTC-NRD-SIL-42", 1_200_000, 0);
        Product hidden = product("Deleted product", shoes, "DEL-001", 1_000, 50);
        hidden.setDeleted(true);
        em.flush();
        em.clear();
    }

    @Test
    void createProductCreatesVariantAndInventory() throws Exception {
        mvc.perform(post("/api/admin/products").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content(body("Executive Leather Folio", "OFC-LTR-FOL-BRN", shoes.getId(), 850000, 450)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.meta.code").value(201))
                .andExpect(jsonPath("$.data.id").isNotEmpty())
                .andExpect(jsonPath("$.data.name").value("Executive Leather Folio"))
                .andExpect(jsonPath("$.data.sku").value("OFC-LTR-FOL-BRN"))
                .andExpect(jsonPath("$.data.categoryName").value("Giày dép"))
                .andExpect(jsonPath("$.data.price").value(850000))
                .andExpect(jsonPath("$.data.stock").value(450))
                .andExpect(jsonPath("$.data.stockStatus").value("IN_STOCK"))
                .andExpect(jsonPath("$.data.variants.length()").value(1));

        Long rows = em.createQuery("select count(i) from Inventory i where i.productVariant.sku = :sku", Long.class)
                .setParameter("sku", "OFC-LTR-FOL-BRN").getSingleResult();
        assertThat(rows).isEqualTo(1);
    }

    @Test
    void createRejectsDuplicateSkuInvalidBodyAndUnknownCategory() throws Exception {
        mvc.perform(post("/api/admin/products").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content(body("Copy", "nk-am-2024-rd", shoes.getId(), 1, 1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.meta.code").value(409003));

        mvc.perform(post("/api/admin/products").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content(body("", "NEW-1", shoes.getId(), -1, 1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.meta.errors.length()").value(2));

        mvc.perform(post("/api/admin/products").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content(body("New", "NEW-1", "missing", 1, 1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.meta.code").value(404005));
    }

    @Test
    void skuHeldBySoftDeletedVariantIsRejectedByUniqueIndexAs409() throws Exception {
        // existsBySku...DeletedFalse không thấy biến thể đã xóa mềm, nhưng UNIQUE index trên sku vẫn chặn.
        ProductVariant old = em.createQuery("select v from ProductVariant v where v.sku = 'DEL-001'", ProductVariant.class)
                .getSingleResult();
        assertThat(old.getProduct().getDeleted()).isTrue();
        old.setDeleted(true);
        em.flush();

        mvc.perform(post("/api/admin/products").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content(body("Reuse", "DEL-001", shoes.getId(), 1, 1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.meta.code").value(409003))
                .andExpect(jsonPath("$.meta.message").value("Mã SKU đã tồn tại"));
    }

    @Test
    void statsSumsValueAndCountsLowAndOutOfStock() throws Exception {
        long expectedValue = 2_450_000L * 124 + 8_900_000L * 8;
        mvc.perform(get("/api/admin/products/stats").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalInventoryValue").value(expectedValue))
                .andExpect(jsonPath("$.data.totalProducts").value(3))
                .andExpect(jsonPath("$.data.totalStock").value(132))
                .andExpect(jsonPath("$.data.lowStockProducts").value(1))
                .andExpect(jsonPath("$.data.outOfStockProducts").value(1))
                .andExpect(jsonPath("$.data.currency").value("VND"));
    }

    @Test
    void listIsPagedFilteredAndSkipsDeletedProducts() throws Exception {
        mvc.perform(get("/api/admin/products").param("size", "2").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.totalPages").value(2));

        mvc.perform(get("/api/admin/products").param("categoryId", electronics.getId()).with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].sku").value("SNY-HDP-XM5-BLK"))
                .andExpect(jsonPath("$.data.items[0].stock").value(8))
                .andExpect(jsonPath("$.data.items[0].stockStatus").value("LOW_STOCK"))
                .andExpect(jsonPath("$.data.items[0].categoryName").value("Điện tử dân dụng"));
    }

    @Test
    void detailReturnsProductOr404() throws Exception {
        mvc.perform(get("/api/admin/products/" + watch.getId()).with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Nordic Minimal Watch"))
                .andExpect(jsonPath("$.data.sku").value("WTC-NRD-SIL-42"))
                .andExpect(jsonPath("$.data.stock").value(0))
                .andExpect(jsonPath("$.data.stockStatus").value("OUT_OF_STOCK"));

        mvc.perform(get("/api/admin/products/missing").with(ADMIN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.meta.code").value(404004));
    }

    @Test
    void updateChangesProductVariantAndStock() throws Exception {
        mvc.perform(put("/api/admin/products/" + nike.getId()).with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody("Nike Air Max Velocity 2", "NK-AM-2024-RD", electronics.getId(), 2_500_000, 5, 0)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Nike Air Max Velocity 2"))
                .andExpect(jsonPath("$.data.categoryId").value(electronics.getId()))
                .andExpect(jsonPath("$.data.price").value(2_500_000))
                .andExpect(jsonPath("$.data.stock").value(5))
                .andExpect(jsonPath("$.data.stockStatus").value("LOW_STOCK"));
        em.flush();
        em.clear();
        Inventory inventory = em.createQuery(
                "select i from Inventory i where i.productVariant.product.id = :id", Inventory.class)
                .setParameter("id", nike.getId()).getSingleResult();
        assertThat(inventory.getQuantityInStock()).isEqualTo(5);

        mvc.perform(put("/api/admin/products/" + nike.getId()).with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody("Nike", "SNY-HDP-XM5-BLK", shoes.getId(), 1, 1, 1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.meta.code").value(409003));
    }

    @Test
    void updateWithStaleVersionIsRejectedAndChangingOnlyPriceStillBumpsVersion() throws Exception {
        mvc.perform(get("/api/admin/products/" + sony.getId()).with(ADMIN))
                .andExpect(jsonPath("$.data.version").value(0));

        // Admin A lưu, chỉ đổi giá (bảng product_variants): version của sản phẩm vẫn phải tăng.
        mvc.perform(put("/api/admin/products/" + sony.getId()).with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody("Sony WH-1000XM5", "SNY-HDP-XM5-BLK", electronics.getId(), 9_500_000, 8, 0)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.price").value(9_500_000))
                .andExpect(jsonPath("$.data.version").value(1));

        // Admin B vẫn đang mở form từ version 0 -> bị từ chối, không ghi đè được.
        mvc.perform(put("/api/admin/products/" + sony.getId()).with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody("Sony đổi tên", "SNY-HDP-XM5-BLK", electronics.getId(), 1, 99, 0)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.meta.code").value(409004));

        mvc.perform(get("/api/admin/products/" + sony.getId()).with(ADMIN))
                .andExpect(jsonPath("$.data.name").value("Sony WH-1000XM5"))
                .andExpect(jsonPath("$.data.price").value(9_500_000))
                .andExpect(jsonPath("$.data.stock").value(8))
                .andExpect(jsonPath("$.data.version").value(1));
    }

    @Test
    void updateWithoutVersionReturns400() throws Exception {
        mvc.perform(put("/api/admin/products/" + sony.getId()).with(ADMIN).contentType(MediaType.APPLICATION_JSON)
                        .content(body("Sony", "SNY-HDP-XM5-BLK", electronics.getId(), 1, 1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.meta.errors[0].field").value("version"));
    }

    @Test
    void searchMatchesNameOrSkuCaseInsensitive() throws Exception {
        mvc.perform(get("/api/admin/products/search").param("keyword", "sony").with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].name").value("Sony WH-1000XM5"));

        mvc.perform(get("/api/admin/products/search").param("keyword", "wtc-nrd").with(ADMIN))
                .andExpect(jsonPath("$.data.items[0].sku").value("WTC-NRD-SIL-42"));

        mvc.perform(get("/api/admin/products/search").param("keyword", "%").with(ADMIN))
                .andExpect(jsonPath("$.data.items.length()").value(0));

        mvc.perform(get("/api/admin/products/search").param("keyword", " ").with(ADMIN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.meta.code").value(400003));
    }

    @Test
    void listQueryCountDoesNotGrowWithProducts() throws Exception {
        long withThree = countListQueries();
        Category toys = category("Đồ chơi");
        for (int i = 0; i < 3; i++) {
            product("Extra " + i, toys, "EXTRA-" + i, 1_000, 20);
        }
        em.flush();
        em.clear();
        long withSix = countListQueries();
        // trang sản phẩm (kèm category qua EntityGraph) + biến thể + tồn kho.
        // Trang đầu chưa đầy nên Spring Data bỏ qua câu count.
        assertThat(withSix).isEqualTo(withThree).isEqualTo(3);
    }

    @Test
    void endpointsRequireAdmin() throws Exception {
        mvc.perform(get("/api/admin/products")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/products").with(user("customer"))).andExpect(status().isForbidden());
    }

    private long countListQueries() throws Exception {
        var statistics = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        long before = statistics.getPrepareStatementCount();
        mvc.perform(get("/api/admin/products").with(ADMIN)).andExpect(status().isOk());
        return statistics.getPrepareStatementCount() - before;
    }

    private Category category(String name) {
        Category category = new Category();
        category.setName(name);
        em.persist(category);
        return category;
    }

    private Product product(String name, Category category, String sku, long price, int stock) {
        Product product = new Product();
        product.setName(name);
        product.setCategory(category);
        em.persist(product);
        ProductVariant variant = new ProductVariant();
        variant.setName("Mặc định");
        variant.setSku(sku);
        variant.setPrice(price);
        variant.setProduct(product);
        em.persist(variant);
        Inventory inventory = new Inventory();
        inventory.setProductVariant(variant);
        inventory.setQuantityInStock(stock);
        em.persist(inventory);
        return product;
    }

    private static String updateBody(String name, String sku, String categoryId, long price, int stock, long version) {
        return """
                {"name":"%s","sku":"%s","categoryId":"%s","price":%d,"stock":%d,"version":%d}
                """.formatted(name, sku, categoryId, price, stock, version);
    }

    private static String body(String name, String sku, String categoryId, long price, int stock) {
        return """
                {"name":"%s","sku":"%s","categoryId":"%s","price":%d,"stock":%d,
                 "description":"Mô tả","thumbnail":"https://cdn.example.com/p.png"}
                """.formatted(name, sku, categoryId, price, stock);
    }
}
