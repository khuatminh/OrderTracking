package com.example.ordertracking.order;

import com.example.ordertracking.entity.*;
import com.example.ordertracking.exception.ApplicationException;
import com.example.ordertracking.service.OrderAdminService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:admin-order-concurrency;MODE=MySQL;DB_CLOSE_DELAY=-1")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AdminOrderConcurrencyTests {
    @Autowired EntityManager em;
    @Autowired OrderAdminService service;
    @Autowired PlatformTransactionManager transactionManager;

    @Test
    void confirmAndRejectAtTheSameTimeOnlyOneWins() throws Exception {
        String[] ids = createPendingOrder();
        List<String> results = runTogether(
                () -> service.confirm(ids[0]).getStatus(),
                () -> service.reject(ids[0]).getStatus());

        assertThat(results).contains("409");
        assertThat(results).containsAnyOf("CONFIRMED", "REJECTED");
        new TransactionTemplate(transactionManager).executeWithoutResult(s -> {
            String status = em.find(Order.class, ids[0]).getStatus();
            int stock = em.find(Inventory.class, ids[1]).getQuantityInStock();
            // Từ chối thắng thì kho được hoàn 3, xác nhận thắng thì kho giữ nguyên.
            assertThat(stock).isEqualTo("REJECTED".equals(status) ? 8 : 5);
        });
    }

    @Test
    void twoRejectsAtTheSameTimeRestoreStockOnlyOnce() throws Exception {
        String[] ids = createPendingOrder();
        List<String> results = runTogether(
                () -> service.reject(ids[0]).getStatus(),
                () -> service.reject(ids[0]).getStatus());

        assertThat(results).containsExactlyInAnyOrder("REJECTED", "409");
        new TransactionTemplate(transactionManager).executeWithoutResult(s ->
                assertThat(em.find(Inventory.class, ids[1]).getQuantityInStock()).isEqualTo(8));
    }

    /** Trả về [orderId, inventoryId]. */
    private String[] createPendingOrder() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        return new TransactionTemplate(transactionManager).execute(s -> {
            User owner = new User(); owner.setUsername("buyer_" + suffix); owner.setName("Buyer");
            owner.setEmail(suffix + "@example.com"); owner.setPhone("0901234567");
            owner.setDob(LocalDate.of(2000, 1, 1)); em.persist(owner);
            Category category = new Category(); category.setName("Cat"); em.persist(category);
            Product product = new Product(); product.setName("P"); product.setCategory(category); em.persist(product);
            ProductVariant variant = new ProductVariant(); variant.setName("V"); variant.setSku("SKU-" + suffix);
            variant.setPrice(100L); variant.setProduct(product); em.persist(variant);
            Inventory inventory = new Inventory(); inventory.setProductVariant(variant);
            inventory.setQuantityInStock(5); em.persist(inventory);
            Order order = new Order(); order.setUser(owner); order.setStatus("PENDING");
            order.setSubtotalAmount(300L); order.setDiscountAmount(0L); order.setShippingFee(0L);
            order.setTotalAmount(300L); order.setRecipientName("Buyer"); order.setRecipientPhone("0901234567");
            order.setShippingAddress("Hà Nội"); em.persist(order);
            OrderItem item = new OrderItem(); item.setOrder(order); item.setProductVariant(variant);
            item.setQuantity(3); item.setUnitPrice(100L); em.persist(item);
            return new String[]{order.getId(), inventory.getId()};
        });
    }

    /** Hai thao tác chạy cùng lúc; lỗi nghiệp vụ được ghi lại bằng HTTP status. */
    @SafeVarargs
    private List<String> runTogether(Callable<String>... tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.length);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<String>> futures = new ArrayList<>();
            for (Callable<String> task : tasks) {
                futures.add(pool.submit(() -> {
                    start.await();
                    try {
                        return task.call();
                    } catch (ApplicationException e) {
                        return String.valueOf(e.getHttpStatus());
                    }
                }));
            }
            start.countDown();
            List<String> results = new ArrayList<>();
            for (Future<String> future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }
}
