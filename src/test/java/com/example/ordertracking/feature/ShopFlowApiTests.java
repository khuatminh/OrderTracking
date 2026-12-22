package com.example.ordertracking.feature;

import com.example.ordertracking.entity.*;
import com.example.ordertracking.service.OrderNotificationJob;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.time.LocalDate;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Đi hết vòng đời qua các API: mua, trả tiền, giao, đánh giá, trả hàng. */
@SpringBootTest(properties = "app.payment.webhook-secret=test-secret")
@ActiveProfiles("test")
@Transactional
class ShopFlowApiTests {
    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 1, 2, 3};

    @Autowired WebApplicationContext context;
    @Autowired EntityManager em;
    @Autowired OrderNotificationJob job;
    MockMvc mvc;
    ProductVariant variant;
    Inventory inventory;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        newUser("buyer");
        newUser("shipper");
        Category category = new Category();
        category.setName("Giày");
        em.persist(category);
        Product product = new Product();
        product.setName("Giày chạy");
        product.setCategory(category);
        em.persist(product);
        variant = new ProductVariant();
        variant.setProduct(product);
        variant.setName("42");
        variant.setSku("FLOW-42");
        variant.setPrice(100_000L);
        em.persist(variant);
        inventory = new Inventory();
        inventory.setProductVariant(variant);
        inventory.setQuantityInStock(5);
        em.persist(inventory);
        Carrier carrier = new Carrier();
        carrier.setName("Flow Express");
        carrier.setCode("FLOW");
        carrier.setIsActive(true);
        em.persist(carrier);
        em.flush();
        em.clear();
    }

    @Test
    void plainHttpBehindProxyIsRedirectedToHttps() throws Exception {
        mvc.perform(get("/api/categories").header("X-Forwarded-Proto", "http"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.startsWith("https://")));
    }

    @Test
    void publicCatalogNeedsNoLoginButReviewsDo() throws Exception {
        String productId = variant.getProduct().getId();
        mvc.perform(get("/api/categories")).andExpect(status().isOk());
        mvc.perform(get("/api/products?keyword=flow-42")).andExpect(jsonPath("$.data.items[0].id").value(productId));
        mvc.perform(get("/api/products/" + productId + "/inventory")).andExpect(jsonPath("$.data[0].stock").value(5));
        mvc.perform(post("/api/products/" + productId + "/reviews").contentType(MediaType.APPLICATION_JSON)
                .content("{\"rating\":5}")).andExpect(status().isUnauthorized());
        // Chưa mua thì không được đánh giá.
        send(post("/api/products/" + productId + "/reviews"), "buyer", "{\"rating\":5}")
                .andExpect(status().isConflict());
    }

    @Test
    void onlinePaymentWebhookConfirmsOrderAndRejectsBadSignature() throws Exception {
        String orderId = checkout("BANK_TRANSFER");
        long total = em.find(Order.class, orderId).getTotalAmount();
        String body = "{\"orderId\":\"" + orderId + "\",\"transactionId\":\"TX1\",\"amount\":" + total + "}";
        mvc.perform(post("/api/payments/webhook").content(body).header("X-Signature", "bad"))
                .andExpect(status().isUnauthorized());
        for (int i = 0; i < 2; i++) { // cổng thanh toán gọi lại: vẫn 200
            mvc.perform(post("/api/payments/webhook").content(body).header("X-Signature", sign(body)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("PAID"));
        }
        em.flush();
        em.clear();
        assertThat(em.find(Order.class, orderId).getStatus()).isEqualTo("CONFIRMED");
    }

    @Test
    void deliveredOrderCanBeReviewedReturnedRestockedAndRefunded() throws Exception {
        String orderId = checkout("COD");
        send(get("/api/orders?status=PENDING"), "buyer", null)
                .andExpect(jsonPath("$.data.orders.items[0].id").value(orderId))
                .andExpect(jsonPath("$.data.orders.items[0].paymentMethod").value("COD"))
                .andExpect(jsonPath("$.data.counts.PENDING").value(1));
        admin(get("/api/admin/orders?keyword=buyer"), null)
                .andExpect(jsonPath("$.data.items[0].items[0].stock").value(3));
        send(post("/api/orders/" + orderId + "/returns"), "buyer", "{\"reason\":\"lỗi\"}")
                .andExpect(status().isConflict());

        admin(patch("/api/admin/orders/" + orderId + "/confirm"), null).andExpect(status().isOk());
        String shipmentId = pickup(orderId);
        job.send();
        mvc.perform(multipart("/api/shipper/shipments/" + shipmentId + "/deliver")
                .file(new MockMultipartFile("photo", "p.png", "image/png", PNG))
                .file(new MockMultipartFile("signature", "s.png", "image/png", PNG))
                .with(user("shipper").roles("SHIPPER"))).andExpect(status().isOk());
        job.send();
        job.send(); // chạy lại không gửi trùng
        assertThat(em.createQuery("select count(n) from OrderNotification n", Long.class).getSingleResult())
                .isEqualTo(2);
        mvc.perform(get("/api/shipper/summary").with(user("shipper").roles("SHIPPER")))
                .andExpect(jsonPath("$.data.done").value(1)).andExpect(jsonPath("$.data.efficiency").value(100));

        String productId = variant.getProduct().getId();
        send(post("/api/products/" + productId + "/reviews"), "buyer", "{\"rating\":4,\"comment\":\"ổn\"}")
                .andExpect(status().isCreated());
        mvc.perform(get("/api/products/" + productId + "/reviews")).andExpect(jsonPath("$.data.average").value(4.0));

        String returnId = JsonPath.read(send(post("/api/orders/" + orderId + "/returns"), "buyer",
                "{\"reason\":\"Sai size\"}").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.data.id");
        move(returnId, "REFUNDED").andExpect(status().isConflict()); // không được nhảy cóc
        move(returnId, "RECEIVED").andExpect(status().isOk());
        move(returnId, "RESTOCKED").andExpect(status().isOk());
        move(returnId, "REFUNDED").andExpect(status().isOk());
        em.flush();
        em.clear();
        assertThat(em.find(Inventory.class, inventory.getId()).getQuantityInStock()).isEqualTo(5);
        admin(get("/api/admin/returns/stats"), null).andExpect(jsonPath("$.data.totalRefunds").isNumber())
                .andExpect(jsonPath("$.data.byStatus.REFUNDED").value(1));
    }

    @Test
    void disabledPaymentMethodBlocksCheckoutAndCarrierCanBeToggled() throws Exception {
        admin(patch("/api/admin/payment-methods/E_WALLET"), "{\"enabled\":false}").andExpect(status().isOk());
        send(post("/api/cart/checkout"), "buyer", checkoutBody(addToCart(), "E_WALLET"))
                .andExpect(status().isConflict());
        String id = JsonPath.read(admin(post("/api/admin/carriers"), "{\"name\":\"GHN\",\"code\":\"ghn\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.data.id");
        admin(post("/api/admin/carriers"), "{\"name\":\"GHN 2\",\"code\":\"GHN\"}").andExpect(status().isConflict());
        admin(patch("/api/admin/carriers/" + id), "{\"active\":false}")
                .andExpect(jsonPath("$.data.active").value(false));
        send(get("/api/admin/carriers"), "buyer", null).andExpect(status().isForbidden());
    }

    @Test
    void passwordChangeNeedsCurrentPassword() throws Exception {
        send(put("/api/auth/password"), "buyer", "{\"currentPassword\":\"nope\",\"newPassword\":\"Moimoi123\"}")
                .andExpect(status().isBadRequest());
    }

    private String addToCart() throws Exception {
        String json = send(post("/api/cart/items"), "buyer",
                "{\"productVariantId\":\"" + variant.getId() + "\",\"quantity\":2}")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.data.items[0].id");
    }

    private String checkoutBody(String itemId, String method) {
        return "{\"recipientName\":\"buyer\",\"recipientPhone\":\"0901234567\",\"shippingAddress\":\"Hà Nội\","
                + "\"paymentMethod\":\"" + method + "\",\"itemIds\":[\"" + itemId + "\"]}";
    }

    private String checkout(String method) throws Exception {
        String json = send(post("/api/cart/checkout"), "buyer", checkoutBody(addToCart(), method))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        em.flush();
        return JsonPath.read(json, "$.data.id");
    }

    private String pickup(String orderId) throws Exception {
        String json = mvc.perform(post("/api/shipper/orders/" + orderId + "/pickup")
                .with(user("shipper").roles("SHIPPER"))).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.data.id");
    }

    private ResultActions move(String returnId, String status) throws Exception {
        return admin(patch("/api/admin/returns/" + returnId), "{\"status\":\"" + status + "\"}");
    }

    private ResultActions admin(MockHttpServletRequestBuilder request, String json) throws Exception {
        if (json != null) request.contentType(MediaType.APPLICATION_JSON).content(json);
        return mvc.perform(request.with(user("admin").roles("ADMIN")));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String username, String json) throws Exception {
        if (json != null) request.contentType(MediaType.APPLICATION_JSON).content(json);
        return mvc.perform(request.with(user(username)));
    }

    private void newUser(String username) {
        User user = new User();
        user.setUsername(username);
        user.setName(username);
        user.setEmail(username + "@example.com");
        user.setPhone("0900000000");
        user.setDob(LocalDate.of(2000, 1, 1));
        em.persist(user);
    }

    private static String sign(String body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec("test-secret".getBytes(), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(body.getBytes("UTF-8")));
    }
}
