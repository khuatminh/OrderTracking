package com.example.ordertracking.cart;

import com.example.ordertracking.dto.cart.AddCartItemRequest;
import com.example.ordertracking.exception.ApplicationErrors;
import com.example.ordertracking.exception.ApplicationException;
import com.example.ordertracking.service.CartService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Không bọc @Transactional: mỗi lời gọi service là một transaction thật, commit/rollback thật. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:add-to-cart;MODE=MySQL;DB_CLOSE_DELAY=-1")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AddToCartTransactionTests {
    @Autowired EntityManager em;
    @Autowired PasswordEncoder encoder;
    @Autowired CartService cartService;
    @Autowired PlatformTransactionManager transactionManager;

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void rejectedAddRollsBackAndLeavesCartUnchanged() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String username = "rb_" + suffix;
        String variantId = tx().execute(s -> {
            CartTestData data = new CartTestData(em, encoder);
            data.user(username);
            return data.variant("RB-" + suffix, 100, 5).getId();
        });
        login(username);
        cartService.addItem(request(variantId, 4));

        assertThatThrownBy(() -> cartService.addItem(request(variantId, 2)))
                .isSameAs(ApplicationErrors.CART_ITEM_UNAVAILABLE);
        assertThat(cartService.getCart().getItems().get(0).getQuantity()).isEqualTo(4);
    }

    @Test
    void concurrentAddsOfSameVariantCreateOneCartAndOneLine() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String username = "race_" + suffix;
        String variantId = tx().execute(s -> {
            CartTestData data = new CartTestData(em, encoder);
            data.user(username);
            return data.variant("RACE-" + suffix, 100, 100).getId();
        });

        int threads = 4;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                login(username);
                try {
                    start.await();
                    cartService.addItem(request(variantId, 1));
                    return "ok";
                } catch (ApplicationException e) {
                    return String.valueOf(e.getHttpStatus());
                } finally {
                    SecurityContextHolder.clearContext();
                }
            }));
        }
        start.countDown();
        List<String> results = new ArrayList<>();
        for (Future<String> future : futures) {
            results.add(future.get(30, TimeUnit.SECONDS));
        }
        pool.shutdownNow();

        assertThat(results).containsOnly("ok");
        tx().executeWithoutResult(s -> {
            assertThat(em.createQuery("select count(c) from Cart c where c.user.username = :u", Long.class)
                    .setParameter("u", username).getSingleResult()).isEqualTo(1);
            List<Integer> lines = em.createQuery(
                            "select i.quantity from CartItem i where i.cart.user.username = :u and i.deleted = false",
                            Integer.class)
                    .setParameter("u", username).getResultList();
            assertThat(lines).containsExactly(threads);
        });
    }

    private TransactionTemplate tx() {
        return new TransactionTemplate(transactionManager);
    }

    private static void login(String username) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(username, null, List.of()));
    }

    private static AddCartItemRequest request(String variantId, int quantity) {
        AddCartItemRequest request = new AddCartItemRequest();
        request.setProductVariantId(variantId);
        request.setQuantity(quantity);
        return request;
    }
}
