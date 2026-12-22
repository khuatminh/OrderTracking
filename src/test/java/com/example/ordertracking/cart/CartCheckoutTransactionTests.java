package com.example.ordertracking.cart;

import com.example.ordertracking.dto.cart.CheckoutRequest;
import com.example.ordertracking.dto.cart.CartSelectionRequest;
import com.example.ordertracking.exception.ApplicationErrors;
import com.example.ordertracking.entity.Cart;
import com.example.ordertracking.entity.CartItem;
import com.example.ordertracking.entity.Inventory;
import com.example.ordertracking.entity.ProductVariant;
import com.example.ordertracking.entity.User;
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
import com.example.ordertracking.exception.ApplicationException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:cart-transactions;MODE=MySQL;DB_CLOSE_DELAY=-1")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CartCheckoutTransactionTests {
    @Autowired private EntityManager em;
    @Autowired private PasswordEncoder encoder;
    @Autowired private CartService cartService;
    @Autowired private PlatformTransactionManager transactionManager;


    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void twoCheckoutsOfTheSameCartCreateOnlyOneOrder() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String username = "same_" + suffix;
        Map<String, List<String>> selections = new LinkedHashMap<>();
        String variantId = transaction().execute(status -> {
            CartTestData data = new CartTestData(em, encoder);
            ProductVariant variant = data.variant("same-" + suffix, 100000, 2);
            String itemId = data.item(data.cart(data.user(username)), variant, 1).getId();
            selections.put(username, List.of(itemId));
            return variant.getId();
        });
        assertThat(checkoutTogether(List.of(username, username), selections)).containsExactlyInAnyOrder(201, 404);
        transaction().executeWithoutResult(status -> {
            assertThat(orderCount(List.of(username))).isEqualTo(1);
            assertThat(remainingStock(variantId)).isEqualTo(1);
        });
    }

    @Test
    void differentUsersCannotBuyTheSameLastUnit() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        List<String> usernames = List.of("first_" + suffix, "second_" + suffix);
        Map<String, List<String>> selections = new LinkedHashMap<>();
        String variantId = transaction().execute(status -> {
            CartTestData data = new CartTestData(em, encoder);
            ProductVariant variant = data.variant("last-" + suffix, 100000, 1);
            for (String username : usernames) {
                User user = data.user(username);
                Cart cart = data.cart(user);
                String itemId = data.item(cart, variant, 1).getId();
                selections.put(username, List.of(itemId));
            }
            return variant.getId();
        });
        assertThat(checkoutTogether(usernames, selections)).containsExactlyInAnyOrder(201, 409);
        transaction().executeWithoutResult(status -> {
            assertThat(orderCount(usernames)).isEqualTo(1);
            assertThat(remainingStock(variantId)).isZero();
        });
    }

    @Test
    void rejectedQuantityUpdateRollsBackTheDatabaseChange() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String username = "rollback_" + suffix;
        String itemId = transaction().execute(status -> {
            CartTestData data = new CartTestData(em, encoder);
            return data.item(data.cart(data.user(username)),
                    data.variant("rollback-" + suffix, 100000, 2), 1).getId();
        });
        LocalDateTime updatedAtBefore = transaction().execute(status ->
                em.find(CartItem.class, itemId).getUpdatedAt());
        authenticate(username);
        assertThatThrownBy(() -> cartService.updateQuantity(itemId, 3))
                .isInstanceOf(ApplicationException.class);
        transaction().executeWithoutResult(status -> {
            CartItem item = em.find(CartItem.class, itemId);
            assertThat(item.getQuantity()).isEqualTo(1);
            assertThat(item.getUpdatedAt()).isEqualTo(updatedAtBefore);
        });
    }

    @Test
    void checkoutRechecksStockAfterAnEarlierCalculation() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String username = "recheck_" + suffix;
        List<String> selectedIds = new ArrayList<>();
        String variantId = transaction().execute(status -> {
            CartTestData data = new CartTestData(em, encoder);
            ProductVariant variant = data.variant("recheck-" + suffix, 100000, 1);
            selectedIds.add(data.item(data.cart(data.user(username)), variant, 1).getId());
            return variant.getId();
        });
        authenticate(username);
        assertThat(cartService.calculate(new CartSelectionRequest(selectedIds)).isCanCheckout()).isTrue();
        transaction().executeWithoutResult(status -> {
            Inventory inventory = em.createQuery("select i from Inventory i where i.productVariant.id = :id",
                    Inventory.class).setParameter("id", variantId).getSingleResult();
            inventory.setQuantityInStock(0);
        });

        assertThatThrownBy(() -> cartService.checkout(checkoutRequest(selectedIds)))
                .isInstanceOf(ApplicationException.class)
                .hasMessageContaining("không khả dụng hoặc không đủ tồn kho");
        transaction().executeWithoutResult(status -> {
            assertThat(orderCount(List.of(username))).isZero();
            assertThat(remainingStock(variantId)).isZero();
            assertThat(em.find(CartItem.class, selectedIds.getFirst()).getDeleted()).isFalse();
        });
    }

    private CheckoutRequest checkoutRequest(List<String> itemIds) {
        return new CheckoutRequest("Minh", "0901234567", "Hà Nội", itemIds, null);
    }

    private List<Integer> checkoutTogether(List<String> usernames, Map<String, List<String>> selections) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            List<Future<Integer>> tasks = new ArrayList<>();
            for (String username : usernames) {
                tasks.add(executor.submit(() -> {
                    start.await();
                    authenticate(username);
                    try {
                        cartService.checkout(checkoutRequest(selections.get(username)));
                        return 201;
                    } catch (ApplicationException exception) {
                        return exception.getHttpStatus();
                    } finally {
                        SecurityContextHolder.clearContext();
                    }
                }));
            }
            start.countDown();
            List<Integer> results = new ArrayList<>();
            for (Future<Integer> task : tasks) {
                results.add(task.get(10, TimeUnit.SECONDS));
            }
            return results;
        }
    }

    private long orderCount(List<String> usernames) {
        return em.createQuery("select count(o) from Order o where o.user.username in :usernames", Long.class)
                .setParameter("usernames", usernames).getSingleResult();
    }

    private int remainingStock(String variantId) {
        return em.createQuery("select i from Inventory i where i.productVariant.id = :id", Inventory.class)
                .setParameter("id", variantId).getSingleResult().getQuantityInStock();
    }

    private TransactionTemplate transaction() {
        return new TransactionTemplate(transactionManager);
    }

    private void authenticate(String username) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(username, null, List.of()));
    }
}
