package com.example.ordertracking.product;

import com.example.ordertracking.dto.product.ProductRequest;
import com.example.ordertracking.entity.Category;
import com.example.ordertracking.exception.ApplicationException;
import com.example.ordertracking.service.ProductAdminService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Không dùng @Transactional ở class: mỗi luồng phải có transaction riêng và commit thật. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:product-concurrency;MODE=MySQL;DB_CLOSE_DELAY=-1")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ProductSkuConcurrencyTests {
    @Autowired ProductAdminService service;
    @Autowired EntityManager em;
    @Autowired PlatformTransactionManager transactionManager;

    @RepeatedTest(5)
    void twoCreatesWithTheSameSkuGiveOne201AndOne409() throws Exception {
        String sku = "RACE-" + UUID.randomUUID().toString().substring(0, 8);
        String categoryId = new TransactionTemplate(transactionManager).execute(status -> {
            Category category = new Category();
            category.setName("Race");
            em.persist(category);
            return category.getId();
        });

        CountDownLatch start = new CountDownLatch(1);
        List<Integer> results = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(2)) {
            List<Future<Integer>> tasks = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                tasks.add(executor.submit(() -> {
                    start.await();
                    try {
                        service.create(new ProductRequest("Race product", sku, categoryId, 1000L, 5, null, null));
                        return 201;
                    } catch (ApplicationException exception) {
                        return exception.getHttpStatus();
                    }
                }));
            }
            start.countDown();
            for (Future<Integer> task : tasks) {
                results.add(task.get(10, TimeUnit.SECONDS));
            }
        }

        assertThat(results).containsExactlyInAnyOrder(201, 409);
        Long rows = new TransactionTemplate(transactionManager).execute(status ->
                em.createQuery("select count(v) from ProductVariant v where v.sku = :sku", Long.class)
                        .setParameter("sku", sku).getSingleResult());
        assertThat(rows).isEqualTo(1);
    }
}
