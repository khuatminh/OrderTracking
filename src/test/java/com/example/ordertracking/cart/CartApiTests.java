package com.example.ordertracking.cart;

import com.example.ordertracking.dto.cart.CheckoutRequest;
import com.example.ordertracking.dto.cart.CartSelectionRequest;
import com.example.ordertracking.entity.Cart;
import com.example.ordertracking.entity.CartItem;
import com.example.ordertracking.entity.Inventory;
import com.example.ordertracking.entity.Order;
import com.example.ordertracking.entity.ProductVariant;
import com.example.ordertracking.entity.User;
import com.example.ordertracking.repository.OrderRepository;
import com.example.ordertracking.exception.ApplicationErrors;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CartApiTests {
    @Autowired private WebApplicationContext context;
    @Autowired private EntityManager em;
    @Autowired private PasswordEncoder encoder;
    @Autowired private JsonMapper jsonMapper;
    @Autowired private OrderRepository orderRepository;
    private MockMvc mvc;
    private CartTestData data;
    private String cartId;
    private String bearingItemId;
    private String hubItemId;
    private String cableItemId;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        data = new CartTestData(em, encoder);
        User user = data.user("cart_user");
        Cart cart = data.cart(user);
        cartId = cart.getId();
        bearingItemId = data.item(cart, data.variant("IND-7729-PX", 1_240_500, 20), 12).getId();
        hubItemId = data.item(cart, data.variant("HUB-990-MOD", 4_850_000, 2), 1).getId();
        cableItemId = data.item(cart, data.variant("CAB-441-EXT", 215_750, 0), 5).getId();
        em.flush();
        em.clear();
    }

    @Test
    void cartReturnsVndTotalsAndAllThreeStockStatuses() throws Exception {
        mvc.perform(get("/api/cart").with(httpBasic("cart_user", CartTestData.PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.code").value(200))
                .andExpect(jsonPath("$.meta.message").value("Thành công"))
                .andExpect(jsonPath("$.data.currency").value("VND"))
                .andExpect(jsonPath("$.data.items.length()").value(3))
                .andExpect(jsonPath("$.data.subtotalAmount").value(20_814_750))
                .andExpect(jsonPath("$.data.discountAmount").value(1_040_738))
                .andExpect(jsonPath("$.data.shippingFee").value(30_000))
                .andExpect(jsonPath("$.data.totalAmount").value(19_804_012))
                .andExpect(jsonPath("$.data.items[*].stockStatus", hasItem("IN_STOCK")))
                .andExpect(jsonPath("$.data.items[*].stockStatus", hasItem("LIMITED_STOCK")))
                .andExpect(jsonPath("$.data.items[*].stockStatus", hasItem("OUT_OF_STOCK")))
                .andExpect(jsonPath("$.data.canCheckout").value(false));
    }

    @Test
    void requestsRequireAuthentication() throws Exception {
        mvc.perform(get("/api/cart")).andExpect(status().isUnauthorized());
    }

    @Test
    void userWithoutCartReceivesEmptyCart() throws Exception {
        data.user("other_user");
        em.flush();
        mvc.perform(get("/api/cart").with(httpBasic("other_user", CartTestData.PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.code").value(200))
                .andExpect(jsonPath("$.meta.message").value("Thành công"))
                .andExpect(jsonPath("$.data.items.length()").value(0))
                .andExpect(jsonPath("$.data.totalAmount").value(0))
                .andExpect(jsonPath("$.data.canCheckout").value(false));
    }

    @Test
    void missingCartReturnsSpecificBusinessCode() throws Exception {
        data.user("no_cart_user");
        em.flush();
        mvc.perform(patch("/api/cart/items/missing-item")
                        .with(httpBasic("no_cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":1}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.CART_NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.meta.message").value("Không tìm thấy giỏ hàng"));
    }

    @Test
    void updateQuantityRecalculatesSummaryAndAudit() throws Exception {
        mvc.perform(patch("/api/cart/items/" + bearingItemId)
                        .with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.code").value(200))
                .andExpect(jsonPath("$.meta.message").value("Thành công"))
                .andExpect(jsonPath("$.data.subtotalAmount").value(8_409_750));
        em.flush();
        em.clear();
        CartItem item = em.find(CartItem.class, bearingItemId);
        assertThat(item.getQuantity()).isEqualTo(2);
        assertThat(item.getUpdatedBy()).isEqualTo("cart_user");
    }

    @Test
    void quantityAboveStockIsRejected() throws Exception {
        mvc.perform(patch("/api/cart/items/" + hubItemId)
                        .with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":3}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.CART_ITEM_UNAVAILABLE.getCode()));
    }

    @Test
    void zeroQuantityUsesExistingValidationHandler() throws Exception {
        mvc.perform(patch("/api/cart/items/" + hubItemId)
                        .with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.meta.errors[?(@.field == 'quantity')].message",
                        hasItem("Số lượng phải lớn hơn 0")));
    }

    @Test
    void anotherUsersItemCannotBeModifiedOrRemoved() throws Exception {
        User other = data.user("other_user");
        Cart cart = data.cart(other);
        ProductVariant variant = em.find(CartItem.class, hubItemId).getProductVariant();
        String foreignItemId = data.item(cart, variant, 1).getId();
        em.flush();
        mvc.perform(patch("/api/cart/items/" + foreignItemId)
                        .with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":1}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.CART_ITEM_NOT_FOUND.getCode()));
        mvc.perform(delete("/api/cart/items/" + foreignItemId)
                        .with(httpBasic("cart_user", CartTestData.PASSWORD)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.CART_ITEM_NOT_FOUND.getCode()));
        assertThat(em.find(CartItem.class, foreignItemId).getDeleted()).isFalse();
    }

    @Test
    void removeItemSoftDeletesAndRecalculates() throws Exception {
        mvc.perform(delete("/api/cart/items/" + cableItemId)
                        .with(httpBasic("cart_user", CartTestData.PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.code").value(200))
                .andExpect(jsonPath("$.meta.message").value("Thành công"))
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.canCheckout").value(true));
        assertThat(em.find(CartItem.class, cableItemId).getDeleted()).isTrue();
    }

    @Test
    void validationReadsLatestStockWithoutDecrementingIt() throws Exception {
        Inventory inventory = em.createQuery("select i from Inventory i where i.productVariant.sku = :sku",
                Inventory.class).setParameter("sku", "CAB-441-EXT").getSingleResult();
        inventory.setQuantityInStock(10);
        mvc.perform(post("/api/cart/validate").with(httpBasic("cart_user", CartTestData.PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.code").value(200))
                .andExpect(jsonPath("$.meta.message").value("Thành công"))
                .andExpect(jsonPath("$.data.canCheckout").value(true));
        assertThat(inventory.getQuantityInStock()).isEqualTo(10);
        assertThat(orderRepository.count()).isZero();
    }

    @Test
    void outOfStockCartCannotBeCheckedOut() throws Exception {
        mvc.perform(post("/api/cart/checkout").with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(checkoutBody(bearingItemId, hubItemId, cableItemId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.CART_NOT_READY.getCode()));
        assertThat(orderRepository.count()).isZero();
    }

    @Test
    void checkoutCreatesOrderAndSnapshotsPriceThenClearsCart() throws Exception {
        em.find(CartItem.class, cableItemId).setDeleted(true);
        var result = mvc.perform(post("/api/cart/checkout")
                        .with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(checkoutBody(bearingItemId, hubItemId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.meta.code").value(201))
                .andExpect(jsonPath("$.meta.message").value("Tạo thành công"))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.currency").value("VND"))
                .andExpect(jsonPath("$.data.totalAmount").value(18_779_200)).andReturn();
        String orderId = jsonMapper.readTree(result.getResponse().getContentAsString()).get("data").get("id").asText();
        em.flush();
        em.clear();
        Order order = em.find(Order.class, orderId);
        assertThat(order.getCreatedBy()).isEqualTo("cart_user");
        assertThat(order.getOrderItems()).hasSize(2);
        assertThat(order.getSubtotalAmount()).isEqualTo(19_736_000L);
        assertThat(order.getOrderItems()).anySatisfy(item -> {
            assertThat(item.getQuantity()).isEqualTo(12);
            assertThat(item.getUnitPrice()).isEqualTo(1_240_500L);
        });
        assertThat(em.createQuery("select sum(i.quantityInStock) from Inventory i", Long.class)
                .getSingleResult()).isEqualTo(9);
        mvc.perform(get("/api/cart").with(httpBasic("cart_user", CartTestData.PASSWORD)))
                .andExpect(jsonPath("$.data.items.length()").value(0));
        mvc.perform(post("/api/cart/checkout").with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(checkoutBody(bearingItemId, hubItemId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.CART_ITEM_NOT_FOUND.getCode()));
        assertThat(orderRepository.count()).isEqualTo(1);
    }

    @Test
    void eachCartLineCreatesAnOrderItemAndStockCanSpanMultipleRows() throws Exception {
        em.find(CartItem.class, cableItemId).setDeleted(true);
        CartItem bearing = em.find(CartItem.class, bearingItemId);
        String extraItemId = data.item(em.find(Cart.class, cartId), bearing.getProductVariant(), 13).getId();
        data.inventory(bearing.getProductVariant(), 5);
        mvc.perform(post("/api/cart/checkout").with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(checkoutBody(bearingItemId, hubItemId, extraItemId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.meta.code").value(201))
                .andExpect(jsonPath("$.meta.message").value("Tạo thành công"));
        em.flush();
        em.clear();
        Order order = orderRepository.findAll().getFirst();
        assertThat(order.getOrderItems()).hasSize(3);
        assertThat(order.getOrderItems()).extracting(item -> item.getQuantity())
                .containsExactlyInAnyOrder(12, 13, 1);
        assertThat(em.createQuery("select sum(i.quantityInStock) from Inventory i", Long.class)
                .getSingleResult()).isEqualTo(1);
    }

    @Test
    void deletedProductCannotBeCheckedOut() throws Exception {
        em.find(CartItem.class, cableItemId).setDeleted(true);
        em.find(CartItem.class, bearingItemId).getProductVariant().getProduct().setDeleted(true);
        mvc.perform(post("/api/cart/checkout").with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(checkoutBody(bearingItemId, hubItemId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.CART_NOT_READY.getCode()));
    }

    @Test
    void checkoutRequiresShippingDetails() throws Exception {
        mvc.perform(post("/api/cart/checkout").with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.meta.errors[?(@.field == 'shippingAddress')].message",
                        hasItem("Địa chỉ giao hàng không được để trống")));
    }
    @Test
    void calculationOnlyIncludesSelectedItemsAndDoesNotChangeStock() throws Exception {
        mvc.perform(post("/api/cart/calculate").with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(calculateBody(bearingItemId, hubItemId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.subtotalAmount").value(19_736_000))
                .andExpect(jsonPath("$.data.discountAmount").value(986_800))
                .andExpect(jsonPath("$.data.shippingFee").value(30_000))
                .andExpect(jsonPath("$.data.totalAmount").value(18_779_200))
                .andExpect(jsonPath("$.data.canCheckout").value(true));
        assertThat(orderRepository.count()).isZero();
        assertThat(em.find(CartItem.class, bearingItemId).getDeleted()).isFalse();
        assertThat(em.find(CartItem.class, hubItemId).getDeleted()).isFalse();
        assertThat(stockFor("HUB-990-MOD")).isEqualTo(2);
        mvc.perform(get("/api/cart").with(httpBasic("cart_user", CartTestData.PASSWORD)))
                .andExpect(jsonPath("$.data.items.length()").value(3))
                .andExpect(jsonPath("$.data.canCheckout").value(false));
    }

    @Test
    void emptySelectionHasZeroTotalAndNoShippingFee() throws Exception {
        mvc.perform(post("/api/cart/calculate").with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(calculateBody()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(0))
                .andExpect(jsonPath("$.data.subtotalAmount").value(0))
                .andExpect(jsonPath("$.data.discountAmount").value(0))
                .andExpect(jsonPath("$.data.shippingFee").value(0))
                .andExpect(jsonPath("$.data.totalAmount").value(0))
                .andExpect(jsonPath("$.data.canCheckout").value(false));
    }

    @Test
    void duplicateSelectedIdsAreNotChargedTwice() throws Exception {
        mvc.perform(post("/api/cart/calculate").with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(calculateBody(hubItemId, hubItemId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.totalAmount").value(4_637_500));
        mvc.perform(post("/api/cart/checkout").with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(checkoutBody(hubItemId, hubItemId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.totalAmount").value(4_637_500));
        em.flush();
        em.clear();
        assertThat(orderRepository.findAll().getFirst().getOrderItems()).hasSize(1);
        assertThat(stockFor("HUB-990-MOD")).isEqualTo(1);
    }

    @Test
    void selectionCannotIncludeAnotherUsersItem() throws Exception {
        User other = data.user("selection_other");
        ProductVariant variant = em.find(CartItem.class, hubItemId).getProductVariant();
        String foreignId = data.item(data.cart(other), variant, 1).getId();
        em.flush();
        mvc.perform(post("/api/cart/calculate").with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(calculateBody(hubItemId, foreignId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.CART_ITEM_NOT_FOUND.getCode()));
        mvc.perform(post("/api/cart/checkout").with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(checkoutBody(hubItemId, foreignId)))
                .andExpect(status().isNotFound());
        assertThat(orderRepository.count()).isZero();
        assertThat(em.find(CartItem.class, foreignId).getDeleted()).isFalse();
        assertThat(em.find(CartItem.class, hubItemId).getDeleted()).isFalse();
    }

    @Test
    void selectionRejectsMissingOrDeletedItems() throws Exception {
        em.find(CartItem.class, cableItemId).setDeleted(true);
        mvc.perform(post("/api/cart/calculate").with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(calculateBody(hubItemId, "missing-id")))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/cart/calculate").with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(calculateBody(cableItemId)))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/cart/checkout").with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(checkoutBody(cableItemId)))
                .andExpect(status().isNotFound());
        assertThat(orderRepository.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"itemIds\":null}", "{\"itemIds\":[\"\"]}", "{\"itemIds\":[null]}"})
    void calculationRequiresAValidIdList(String body) throws Exception {
        mvc.perform(post("/api/cart/calculate").with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.meta.code").value(400));
    }

    @Test
    void selectedCheckoutLeavesOtherCartItemsAndStockUntouched() throws Exception {
        var result = mvc.perform(post("/api/cart/checkout")
                        .with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(checkoutBody(hubItemId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.subtotalAmount").value(4_850_000))
                .andExpect(jsonPath("$.data.discountAmount").value(242_500))
                .andExpect(jsonPath("$.data.shippingFee").value(30_000))
                .andExpect(jsonPath("$.data.totalAmount").value(4_637_500)).andReturn();
        String orderId = jsonMapper.readTree(result.getResponse().getContentAsString()).get("data").get("id").asText();
        em.flush();
        em.clear();
        Order order = em.find(Order.class, orderId);
        assertThat(order.getOrderItems()).hasSize(1);
        assertThat(order.getOrderItems().getFirst().getProductVariant().getSku()).isEqualTo("HUB-990-MOD");
        assertThat(em.find(CartItem.class, hubItemId).getDeleted()).isTrue();
        assertThat(em.find(CartItem.class, bearingItemId).getDeleted()).isFalse();
        assertThat(em.find(CartItem.class, cableItemId).getDeleted()).isFalse();
        assertThat(stockFor("HUB-990-MOD")).isEqualTo(1);
        assertThat(stockFor("IND-7729-PX")).isEqualTo(20);
        assertThat(stockFor("CAB-441-EXT")).isZero();
        mvc.perform(get("/api/cart").with(httpBasic("cart_user", CartTestData.PASSWORD)))
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.items[*].id", hasItem(cableItemId)))
                .andExpect(jsonPath("$.data.items[*].id", hasItem(bearingItemId)));
    }

    @Test
    void checkoutRecalculatesPricesInsteadOfReusingAnEarlierTotal() throws Exception {
        mvc.perform(post("/api/cart/calculate").with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(calculateBody(hubItemId)))
                .andExpect(jsonPath("$.data.totalAmount").value(4_637_500));
        em.find(CartItem.class, hubItemId).getProductVariant().setPrice(6_000_000L);
        em.flush();
        mvc.perform(post("/api/cart/checkout").with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(checkoutBody(hubItemId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.totalAmount").value(5_730_000));
        em.flush();
        em.clear();
        assertThat(orderRepository.findAll().getFirst().getOrderItems().getFirst().getUnitPrice())
                .isEqualTo(6_000_000L);
    }

    @Test
    void checkoutRequiresAnExplicitNonemptySelection() throws Exception {
        String addressOnly = jsonMapper.writeValueAsString(java.util.Map.of(
                "recipientName", "Minh", "recipientPhone", "0901234567", "shippingAddress", "Hà Nội"));
        mvc.perform(post("/api/cart/checkout").with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(addressOnly))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.meta.errors[?(@.field == 'itemIds')].message",
                        hasItem("Vui lòng chọn ít nhất một sản phẩm để thanh toán")));
        mvc.perform(post("/api/cart/checkout").with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(checkoutBody()))
                .andExpect(status().isBadRequest());
        assertThat(orderRepository.count()).isZero();
    }

    @Test
    void selectedLinesOfTheSameVariantMustFitCombinedStock() throws Exception {
        ProductVariant variant = em.find(CartItem.class, hubItemId).getProductVariant();
        String extraId = data.item(em.find(Cart.class, cartId), variant, 2).getId();
        em.flush();
        mvc.perform(post("/api/cart/calculate").with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(calculateBody(hubItemId, extraId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.canCheckout").value(false));
        mvc.perform(post("/api/cart/checkout").with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(checkoutBody(hubItemId, extraId)))
                .andExpect(status().isConflict());
        assertThat(orderRepository.count()).isZero();
        assertThat(stockFor("HUB-990-MOD")).isEqualTo(2);
        assertThat(em.find(CartItem.class, hubItemId).getDeleted()).isFalse();
        assertThat(em.find(CartItem.class, extraId).getDeleted()).isFalse();
    }

    @Test
    void validationCanAlsoUseTheSelectedItems() throws Exception {
        mvc.perform(post("/api/cart/validate").with(httpBasic("cart_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(calculateBody(hubItemId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.canCheckout").value(true));
    }

    private String calculateBody(String... itemIds) {
        return jsonMapper.writeValueAsString(new CartSelectionRequest(java.util.List.of(itemIds)));
    }

    @Test
    void emptySelectionAlsoWorksForAUserWithoutACart() throws Exception {
        data.user("empty_selection_user");
        em.flush();
        mvc.perform(post("/api/cart/calculate").with(httpBasic("empty_selection_user", CartTestData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON).content(calculateBody()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalAmount").value(0))
                .andExpect(jsonPath("$.data.shippingFee").value(0))
                .andExpect(jsonPath("$.data.canCheckout").value(false));
    }

    private long stockFor(String sku) {
        return em.createQuery("select sum(i.quantityInStock) from Inventory i where i.productVariant.sku = :sku",
                Long.class).setParameter("sku", sku).getSingleResult();
    }

    private String checkoutBody(String... itemIds) {
        return jsonMapper.writeValueAsString(new CheckoutRequest(
                "Nguyễn Minh", "0901234567", "123 Nguyễn Trãi, Hà Nội", java.util.List.of(itemIds), null));
    }

}
