package com.example.ordertracking.shipper;

import com.example.ordertracking.entity.*;
import com.example.ordertracking.exception.ApplicationErrors;
import com.example.ordertracking.service.DeliveryProofStorage;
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
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.nio.file.Files;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ShipperApiTests {
    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};
    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3};

    @Autowired WebApplicationContext context;
    @Autowired EntityManager em;
    @Autowired DeliveryProofStorage storage;
    MockMvc mvc;
    User buyer;
    Order order;
    Carrier carrier;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        buyer = newUser("buyer");
        newUser("shipper1");
        newUser("shipper2");
        carrier = new Carrier(); carrier.setName("Express"); carrier.setCode("EXP"); carrier.setIsActive(true);
        em.persist(carrier);
        order = order("CONFIRMED", 2, 3);
        order("PENDING", 1);
        em.flush();
    }

    @Test
    void pendingListsOnlyConfirmedOrdersWithItemCount() throws Exception {
        mvc.perform(get("/api/shipper/orders/pending").with(shipper("shipper1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].orderId").value(order.getId()))
                .andExpect(jsonPath("$.data[0].totalQuantity").value(5))
                .andExpect(jsonPath("$.data[0].recipientName").value("buyer"));
    }

    @Test
    void pickupCreatesShipmentAssignedToShipper() throws Exception {
        String shipmentId = pickup("shipper1");
        em.flush(); em.clear();
        Shipment shipment = em.find(Shipment.class, shipmentId);
        assertThat(shipment.getStatus()).isEqualTo("PICKED_UP");
        assertThat(shipment.getShipper().getUsername()).isEqualTo("shipper1");
        assertThat(shipment.getCarrier().getId()).isEqualTo(carrier.getId());
        assertThat(shipment.getTrackingNumber()).startsWith("SHP-");
        assertThat(em.find(Order.class, order.getId()).getStatus()).isEqualTo("SHIPPING");
        // Khách thấy ngay mốc PICKED_UP trên API hành trình, actor là shipper.
        mvc.perform(get("/api/orders/" + order.getId() + "/tracking").with(user("buyer")))
                .andExpect(jsonPath("$.data.timeline[0].status").value("PICKED_UP"))
                .andExpect(jsonPath("$.data.timeline[0].actor").value("shipper1"));
    }

    @Test
    void cannotPickupTwiceOrPickupUnconfirmedOrder() throws Exception {
        pickup("shipper1");
        mvc.perform(post("/api/shipper/orders/" + order.getId() + "/pickup").with(shipper("shipper2")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.ORDER_STATUS_INVALID.getCode()));
        mvc.perform(post("/api/shipper/orders/missing/pickup").with(shipper("shipper2")))
                .andExpect(status().isNotFound());
    }

    @Test
    void pickupWithoutActiveCarrierReturns409() throws Exception {
        carrier.setIsActive(false); em.flush();
        mvc.perform(post("/api/shipper/orders/" + order.getId() + "/pickup").with(shipper("shipper1")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.NO_ACTIVE_CARRIER.getCode()));
        em.flush(); em.clear();
        assertThat(em.find(Order.class, order.getId()).getStatus()).isEqualTo("CONFIRMED");
    }

    @Test
    void myShipmentsOnlyShowsMyActiveShipments() throws Exception {
        String mine = pickup("shipper1");
        Order other = order("CONFIRMED", 1); em.flush();
        mvc.perform(post("/api/shipper/orders/" + other.getId() + "/pickup").with(shipper("shipper2")))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/shipper/shipments").with(shipper("shipper1")))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(mine))
                .andExpect(jsonPath("$.data[0].totalQuantity").value(5))
                .andExpect(jsonPath("$.data[0].recipientPhone").value("0901234567"));
    }

    @Test
    void updateStatusAddsTrackingLog() throws Exception {
        String id = pickup("shipper1");
        mvc.perform(patchStatus(id, "{\"status\":\"IN_TRANSIT\",\"location\":\"Hub Quận 7\"}", "shipper1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("IN_TRANSIT"));
        mvc.perform(get("/api/orders/" + order.getId() + "/tracking").with(user("buyer")))
                .andExpect(jsonPath("$.data.currentLocation").value("Hub Quận 7"))
                .andExpect(jsonPath("$.data.timeline.length()").value(3));
    }

    @Test
    void failedNeedsReasonAndCancelsOrder() throws Exception {
        Payment cod = new Payment(); cod.setOrder(order); cod.setPaymentMethod("COD");
        cod.setAmount(order.getTotalAmount()); cod.setStatus("PENDING"); em.persist(cod);
        String id = pickup("shipper1");
        mvc.perform(patchStatus(id, "{\"status\":\"FAILED\"}", "shipper1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.FAILED_REASON_REQUIRED.getCode()));
        mvc.perform(patchStatus(id, "{\"status\":\"FAILED\",\"note\":\"Không liên hệ được người nhận\"}", "shipper1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("FAILED"))
                .andExpect(jsonPath("$.data.orderStatus").value("CANCELLED"));

        // Mỗi đơn chỉ giao một lần: không còn trong hàng đợi, không nhận lại được, kiện cũ đã kết thúc.
        mvc.perform(get("/api/shipper/shipments").with(shipper("shipper1"))).andExpect(jsonPath("$.data").isEmpty());
        mvc.perform(get("/api/shipper/orders/pending").with(shipper("shipper2"))).andExpect(jsonPath("$.data").isEmpty());
        mvc.perform(post("/api/shipper/orders/" + order.getId() + "/pickup").with(shipper("shipper2")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.ORDER_STATUS_INVALID.getCode()));
        mvc.perform(patchStatus(id, "{\"status\":\"IN_TRANSIT\"}", "shipper1")).andExpect(status().isConflict());

        // Hàng (2 + 3) được trả về kho, COD chưa thu thì payment bị hủy.
        em.flush(); em.clear();
        Long restored = em.createQuery("""
                select coalesce(sum(i.quantityInStock), 0) from Inventory i
                where i.productVariant.id in (select oi.productVariant.id from OrderItem oi where oi.order.id = :id)
                """, Long.class).setParameter("id", order.getId()).getSingleResult();
        assertThat(restored).isEqualTo(5L);
        assertThat(em.find(Payment.class, cod.getId()).getStatus()).isEqualTo("CANCELLED");
    }

    @Test
    void deliveredAndPickedUpCannotBeSetThroughStatusApi() throws Exception {
        String id = pickup("shipper1");
        mvc.perform(patchStatus(id, "{\"status\":\"DELIVERED\"}", "shipper1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.SHIPMENT_STATUS_INVALID.getCode()));
        mvc.perform(patchStatus(id, "{\"status\":\"PICKED_UP\"}", "shipper1")).andExpect(status().isConflict());
        mvc.perform(patchStatus(id, "{\"status\":\"NOT_A_STATUS\"}", "shipper1")).andExpect(status().isBadRequest());
        mvc.perform(patchStatus(id, "{}", "shipper1")).andExpect(status().isBadRequest());
    }

    @Test
    void otherShipperCannotTouchMyShipment() throws Exception {
        String id = pickup("shipper1");
        mvc.perform(patchStatus(id, "{\"status\":\"IN_TRANSIT\"}", "shipper2"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.SHIPMENT_NOT_FOUND.getCode()));
        mvc.perform(deliver(id, png("photo"), jpeg("signature"), "shipper2")).andExpect(status().isNotFound());
    }

    @Test
    void deliverSavesProofAndCompletesOrderAndCollectsCod() throws Exception {
        Payment cod = new Payment(); cod.setOrder(order); cod.setPaymentMethod("COD");
        cod.setAmount(order.getTotalAmount()); cod.setStatus("PENDING"); em.persist(cod);
        String id = pickup("shipper1");

        mvc.perform(deliver(id, png("photo"), jpeg("signature"), "shipper1").param("location", "254 Nguyễn Văn Linh"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DELIVERED"))
                .andExpect(jsonPath("$.data.orderStatus").value("DELIVERED"))
                .andExpect(jsonPath("$.data.deliveredAt").exists())
                .andExpect(jsonPath("$.data.proofPhotoUrl").value(org.hamcrest.Matchers.endsWith(".png")))
                .andExpect(jsonPath("$.data.signatureUrl").value(org.hamcrest.Matchers.endsWith(".jpg")));
        em.flush(); em.clear();
        Shipment shipment = em.find(Shipment.class, id);
        assertThat(Files.readAllBytes(storage.resolve(shipment.getProofPhotoUrl()))).isEqualTo(PNG);
        assertThat(Files.readAllBytes(storage.resolve(shipment.getSignatureUrl()))).isEqualTo(JPEG);
        Payment paid = em.find(Payment.class, cod.getId());
        assertThat(paid.getStatus()).isEqualTo("PAID");
        assertThat(paid.getPaidAt()).isNotNull();
        mvc.perform(deliver(id, png("photo"), jpeg("signature"), "shipper1")).andExpect(status().isConflict());
    }

    @Test
    void deliverRejectsMissingOrFakeImages() throws Exception {
        String id = pickup("shipper1");
        // File text nhưng khai là image/png: bị chặn nhờ kiểm tra magic bytes.
        MockMultipartFile fake = new MockMultipartFile("photo", "x.png", "image/png", "hello".getBytes());
        mvc.perform(deliver(id, fake, jpeg("signature"), "shipper1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.DELIVERY_PROOF_INVALID.getCode()));
        mvc.perform(multipart("/api/shipper/shipments/" + id + "/deliver").file(png("photo")).with(shipper("shipper1")))
                .andExpect(status().isBadRequest());
        em.flush(); em.clear();
        assertThat(em.find(Shipment.class, id).getStatus()).isEqualTo("PICKED_UP");
    }

    @Test
    void onlyShipperRoleCanCallShipperApis() throws Exception {
        mvc.perform(get("/api/shipper/orders/pending")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/shipper/orders/pending").with(user("buyer"))).andExpect(status().isForbidden());
        mvc.perform(post("/api/shipper/orders/" + order.getId() + "/pickup").with(user("admin").roles("ADMIN")))
                .andExpect(status().isForbidden());
    }

    private String pickup(String shipper) throws Exception {
        String body = mvc.perform(post("/api/shipper/orders/" + order.getId() + "/pickup").with(shipper(shipper)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.meta.code").value(201))
                .andExpect(jsonPath("$.data.status").value("PICKED_UP"))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.data.id");
    }

    private org.springframework.test.web.servlet.RequestBuilder patchStatus(String id, String json, String shipper) {
        return patch("/api/shipper/shipments/" + id + "/status").with(shipper(shipper))
                .contentType(MediaType.APPLICATION_JSON).content(json);
    }

    private org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder deliver(
            String id, MockMultipartFile photo, MockMultipartFile signature, String shipper) {
        var builder = multipart("/api/shipper/shipments/" + id + "/deliver").file(photo).file(signature);
        builder.with(shipper(shipper));
        return builder;
    }

    private static MockMultipartFile png(String name) {
        return new MockMultipartFile(name, name + ".png", "image/png", PNG);
    }

    private static MockMultipartFile jpeg(String name) {
        return new MockMultipartFile(name, name + ".jpg", "image/jpeg", JPEG);
    }

    private static RequestPostProcessor shipper(String username) {
        return user(username).roles("SHIPPER");
    }

    private User newUser(String username) {
        User user = new User(); user.setUsername(username); user.setName(username);
        user.setEmail(username + "@example.com"); user.setPhone("0901234567");
        user.setDob(LocalDate.of(2000, 1, 1)); em.persist(user);
        return user;
    }

    private Order order(String status, int... quantities) {
        Order order = new Order(); order.setUser(buyer); order.setStatus(status);
        order.setSubtotalAmount(500L); order.setDiscountAmount(0L); order.setShippingFee(0L);
        order.setTotalAmount(500L); order.setRecipientName("buyer"); order.setRecipientPhone("0901234567");
        order.setShippingAddress("254 Nguyễn Văn Linh, Quận 7"); em.persist(order);
        for (int quantity : List.of(java.util.Arrays.stream(quantities).boxed().toArray(Integer[]::new))) {
            Category category = new Category(); category.setName("C"); em.persist(category);
            Product product = new Product(); product.setName("P"); product.setCategory(category); em.persist(product);
            ProductVariant variant = new ProductVariant(); variant.setName("V");
            variant.setSku("SKU-" + java.util.UUID.randomUUID()); variant.setPrice(100L); variant.setProduct(product);
            em.persist(variant);
            OrderItem item = new OrderItem(); item.setOrder(order); item.setProductVariant(variant);
            item.setQuantity(quantity); item.setUnitPrice(100L); em.persist(item);
        }
        return order;
    }
}
