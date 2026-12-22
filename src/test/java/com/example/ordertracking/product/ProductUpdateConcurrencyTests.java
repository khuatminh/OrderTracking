package com.example.ordertracking.product;

import com.example.ordertracking.entity.Category;
import com.example.ordertracking.entity.Inventory;
import com.example.ordertracking.entity.Product;
import com.example.ordertracking.entity.ProductVariant;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** Hai admin cùng mở form ở version 0 và bấm lưu cùng lúc: chỉ một người lưu được. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:product-update-concurrency;MODE=MySQL;DB_CLOSE_DELAY=-1")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ProductUpdateConcurrencyTests {
    @Autowired WebApplicationContext context;
    @Autowired EntityManager em;
    @Autowired PlatformTransactionManager transactionManager;
    MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @RepeatedTest(5)
    void twoSavesFromTheSameVersionGiveOne200AndOne409() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String sku = "EDIT-" + suffix;
        String[] ids = transaction().execute(status -> {
            Category category = new Category();
            category.setName("Edit race");
            em.persist(category);
            Product product = new Product();
            product.setName("Before");
            product.setCategory(category);
            em.persist(product);
            ProductVariant variant = new ProductVariant();
            variant.setName("Mặc định");
            variant.setSku(sku);
            variant.setPrice(1000L);
            variant.setProduct(product);
            em.persist(variant);
            Inventory inventory = new Inventory();
            inventory.setProductVariant(variant);
            inventory.setQuantityInStock(10);
            em.persist(inventory);
            return new String[]{product.getId(), category.getId()};
        });

        CountDownLatch start = new CountDownLatch(1);
        List<Integer> results = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(2)) {
            List<Future<Integer>> tasks = new ArrayList<>();
            for (String name : List.of("Admin A", "Admin B")) {
                tasks.add(executor.submit(() -> {
                    start.await();
                    String body = """
                            {"name":"%s","sku":"%s","categoryId":"%s","price":2000,"stock":5,"version":0}
                            """.formatted(name, sku, ids[1]);
                    return mvc.perform(put("/api/admin/products/" + ids[0])
                                    .with(user("admin").roles("ADMIN"))
                                    .contentType(MediaType.APPLICATION_JSON).content(body))
                            .andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
            for (Future<Integer> task : tasks) {
                results.add(task.get(10, TimeUnit.SECONDS));
            }
        }

        assertThat(results).containsExactlyInAnyOrder(200, 409);
        Long version = transaction().execute(status -> em.find(Product.class, ids[0]).getVersion());
        assertThat(version).isEqualTo(1);
    }

    private TransactionTemplate transaction() {
        return new TransactionTemplate(transactionManager);
    }
}
