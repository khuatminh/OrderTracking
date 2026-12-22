package com.example.ordertracking.cart;

import com.example.ordertracking.entity.Cart;
import com.example.ordertracking.entity.ProductVariant;
import com.example.ordertracking.entity.User;
import com.example.ordertracking.exception.ApplicationErrors;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AddToCartApiTests {
    @Autowired WebApplicationContext context;
    @Autowired EntityManager em;
    @Autowired PasswordEncoder encoder;
    MockMvc mvc;
    CartTestData data;
    ProductVariant variant;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        data = new CartTestData(em, encoder);
        data.user("shopper");
        variant = data.variant("ADD-RED-42", 250_000, 10);
        em.flush();
    }

    @Test
    void firstAddCreatesCartAndLine() throws Exception {
        add(variant.getId(), 2)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").exists())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].productVariantId").value(variant.getId()))
                .andExpect(jsonPath("$.data.items[0].quantity").value(2))
                .andExpect(jsonPath("$.data.subtotalAmount").value(500_000))
                .andExpect(jsonPath("$.data.canCheckout").value(true));
        assertThat(em.createQuery("select count(c) from Cart c where c.user.username = 'shopper'", Long.class)
                .getSingleResult()).isEqualTo(1);
    }

    @Test
    void addingSameVariantAgainMergesQuantity() throws Exception {
        add(variant.getId(), 2).andExpect(status().isOk());
        add(variant.getId(), 3)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].quantity").value(5));
    }

    @Test
    void differentVariantsGetSeparateLines() throws Exception {
        ProductVariant other = data.variant("ADD-BLUE-42", 100_000, 5);
        add(variant.getId(), 1).andExpect(status().isOk());
        add(other.getId(), 1)
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.subtotalAmount").value(350_000));
    }

    @Test
    void usesExistingCartAndExistingLine() throws Exception {
        User owner = em.createQuery("select u from User u where u.username = 'shopper'", User.class).getSingleResult();
        Cart cart = data.cart(owner);
        data.item(cart, variant, 4);
        em.flush();
        add(variant.getId(), 1)
                .andExpect(jsonPath("$.data.id").value(cart.getId()))
                .andExpect(jsonPath("$.data.items[0].quantity").value(5));
    }

    @Test
    void moreThanStockReturns409() throws Exception {
        add(variant.getId(), 11)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.CART_ITEM_UNAVAILABLE.getCode()));
    }

    @Test
    void deletedVariantOrProductIsRejected() throws Exception {
        add("missing-variant", 1)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.VARIANT_NOT_FOUND.getCode()));
        variant.setDeleted(true); em.flush();
        add(variant.getId(), 1).andExpect(status().isNotFound());

        ProductVariant stopped = data.variant("ADD-STOPPED", 1_000, 5);
        stopped.getProduct().setDeleted(true); em.flush();
        add(stopped.getId(), 1).andExpect(status().isConflict());
    }

    @Test
    void mergedQuantityAboveLimitReturns400() throws Exception {
        ProductVariant bulk = data.variant("ADD-BULK", 1, 50_000);
        add(bulk.getId(), 10_000).andExpect(status().isOk());
        add(bulk.getId(), 1)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.CART_QUANTITY_LIMIT.getCode()));
    }

    @Test
    void validatesBodyAndRequiresLogin() throws Exception {
        add(variant.getId(), 0).andExpect(status().isBadRequest());
        add(variant.getId(), 10_001).andExpect(status().isBadRequest());
        mvc.perform(post("/api/cart/items").with(user("shopper"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.meta.errors[0].field").value("productVariantId"));
        mvc.perform(post("/api/cart/items").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productVariantId\":\"" + variant.getId() + "\",\"quantity\":1}"))
                .andExpect(status().isUnauthorized());
    }

    private ResultActions add(String variantId, int quantity) throws Exception {
        return mvc.perform(post("/api/cart/items").with(user("shopper"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productVariantId\":\"" + variantId + "\",\"quantity\":" + quantity + "}"));
    }
}
