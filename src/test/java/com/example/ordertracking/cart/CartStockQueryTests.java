package com.example.ordertracking.cart;

import com.example.ordertracking.dto.cart.CartItemResponse;
import com.example.ordertracking.dto.cart.CartResponse;
import com.example.ordertracking.entity.Cart;
import com.example.ordertracking.entity.Inventory;
import com.example.ordertracking.entity.ProductVariant;
import com.example.ordertracking.service.CartService;
import jakarta.persistence.EntityManager;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:cart-stock-queries;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.jpa.properties.hibernate.session_factory.statement_inspector="
                + "com.example.ordertracking.cart.CartStockQueryTests$SqlCapture"
})
@ActiveProfiles("test")
@Transactional
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
public class CartStockQueryTests {

    @Autowired private EntityManager em;
    @Autowired private PasswordEncoder encoder;
    @Autowired private CartService cartService;

    @AfterEach
    void clearSqlCapture() {
        SqlCapture.STATEMENTS.remove();
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 3, 10})
    @WithMockUser(username = "stock_query_user")
    void inventorySelectCountStaysOneAsTheCartGrows(int variantCount) {
        CartTestData data = new CartTestData(em, encoder);
        Cart cart = data.cart(data.user("stock_query_user"));
        Map<String, Long> expectedStock = new LinkedHashMap<>();
        for (int i = 0; i < variantCount; i++) {
            String sku = "stock-query-" + i;
            data.item(cart, data.variant(sku, 100000, i + 2), 1);
            expectedStock.put(sku, (long) i + 2);
        }
        startMeasurement();

        CartResponse response = cartService.getCart();

        assertThat(response.getItems()).hasSize(variantCount);
        for (CartItemResponse item : response.getItems()) {
            assertThat(item.getStockQuantity()).isEqualTo(expectedStock.get(item.getSku()));
        }
        assertThat(inventorySelectCount()).as("Inventory SELECTs for %s variants", variantCount)
                .isEqualTo(1);
    }

    @Test
    @WithMockUser(username = "no_inventory_user")
    void missingOrDeletedInventoryIsTreatedAsZeroStock() {
        CartTestData data = new CartTestData(em, encoder);
        Cart cart = data.cart(data.user("no_inventory_user"));
        ProductVariant missing = data.variant("missing-inventory", 100000, 10);
        ProductVariant deleted = data.variant("deleted-inventory", 100000, 10);
        data.item(cart, missing, 1);
        data.item(cart, deleted, 1);
        for (Inventory inventory : em.createQuery("select i from Inventory i", Inventory.class)
                .getResultList()) {
            if (inventory.getProductVariant().getId().equals(missing.getId())) {
                em.remove(inventory);
            } else {
                inventory.setDeleted(true);
            }
        }
        startMeasurement();

        CartResponse response = cartService.getCart();

        assertThat(response.getItems()).hasSize(2).allSatisfy(item -> {
            assertThat(item.getStockQuantity()).isZero();
            assertThat(item.getStockStatus()).isEqualTo("OUT_OF_STOCK");
            assertThat(item.isAvailable()).isFalse();
        });
        assertThat(inventorySelectCount()).isEqualTo(1);
    }

    @Test
    @WithMockUser(username = "empty_stock_user")
    void emptyCartSkipsTheInventoryQuery() {
        CartTestData data = new CartTestData(em, encoder);
        data.cart(data.user("empty_stock_user"));
        startMeasurement();

        CartResponse response = cartService.getCart();

        assertThat(response.getItems()).isEmpty();
        assertThat(inventorySelectCount()).isZero();
    }

    @Test
    void directCartReadRequiresAuthentication() {
        SecurityContextHolder.clearContext();

        assertThatThrownBy(cartService::getCart)
                .isInstanceOf(AuthenticationCredentialsNotFoundException.class);
    }

    private void startMeasurement() {
        em.flush();
        em.clear();
        SqlCapture.STATEMENTS.get().clear();
    }

    private long inventorySelectCount() {
        return SqlCapture.STATEMENTS.get().stream()
                .map(sql -> sql.strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " "))
                .filter(sql -> sql.startsWith("select ") && sql.contains(" from inventory "))
                .count();
    }

    public static class SqlCapture implements StatementInspector {
        static final ThreadLocal<List<String>> STATEMENTS = ThreadLocal.withInitial(ArrayList::new);

        @Override
        public String inspect(String sql) {
            STATEMENTS.get().add(sql);
            return sql;
        }
    }
}
