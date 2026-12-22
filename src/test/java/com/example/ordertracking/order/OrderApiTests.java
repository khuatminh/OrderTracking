package com.example.ordertracking.order;

import com.example.ordertracking.entity.*;
import com.example.ordertracking.exception.ApplicationErrors;
import com.example.ordertracking.service.OrderQueryService;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@ActiveProfiles("test")
@Transactional
class OrderApiTests {
    @Autowired WebApplicationContext context;
    @Autowired EntityManager em;
    @Autowired OrderQueryService service;
    MockMvc mvc;
    User owner;
    Order order;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        owner = new User(); owner.setUsername("owner"); owner.setName("Nguyễn Minh");
        owner.setEmail("owner@example.com"); owner.setPhone("0901234567");
        owner.setDob(LocalDate.of(2000, 1, 1)); em.persist(owner);
        order = new Order(); order.setUser(owner); order.setStatus("PENDING");
        order.setSubtotalAmount(200000L); order.setDiscountAmount(20000L);
        order.setShippingFee(30000L); order.setTotalAmount(210000L);
        order.setRecipientName(owner.getName()); order.setRecipientPhone(owner.getPhone());
        order.setShippingAddress("123 Nguyễn Trãi, Hà Nội"); em.persist(order);
        em.flush();
    }

    @Test
    void detailUsesOrderPriceSnapshotAndExcludesDeletedItemsAndPayments() throws Exception {
        OrderItem item = addItem("RUN-RED"); item.setQuantity(2); item.setUnitPrice(100000L);
        item.getProductVariant().setPrice(999999L);
        OrderItem hidden = addItem("HIDDEN"); hidden.setDeleted(true);
        payment(210000, false); payment(999999, true);
        em.flush(); em.clear();
        mvc.perform(get("/api/orders/" + order.getId()).with(user("owner")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.meta.code").value(200))
                .andExpect(jsonPath("$.data.id").value(order.getId()))
                .andExpect(jsonPath("$.data.currency").value("VND"))
                .andExpect(jsonPath("$.data.totalQuantity").value(2))
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].unitPrice").value(100000))
                .andExpect(jsonPath("$.data.items[0].lineTotal").value(200000))
                .andExpect(jsonPath("$.data.items[0].size").value("42"))
                .andExpect(jsonPath("$.data.items[0].thumbnail").value("/images/runner.png"))
                .andExpect(jsonPath("$.data.payments.length()").value(1))
                .andExpect(jsonPath("$.data.payments[0].paymentMethod").value("BANK_TRANSFER"))
                .andExpect(jsonPath("$.data.payments[0].transactionId").doesNotExist())
                .andExpect(jsonPath("$.data.totalAmount").value(210000))
                .andExpect(jsonPath("$.data.recipientName").value("Nguyễn Minh"))
                .andExpect(jsonPath("$.data.tracking").doesNotExist());
    }

    @Test
    void detailRequiresAuthentication() throws Exception {
        mvc.perform(get("/api/orders/" + order.getId())).andExpect(status().isUnauthorized());
        assertThatThrownBy(() -> service.getMyOrder(order.getId()))
                .isInstanceOf(org.springframework.security.core.AuthenticationException.class);
    }

    @Test
    void anotherUserCannotReadDetailsEvenWithAdminRole() throws Exception {
        mvc.perform(get("/api/orders/" + order.getId()).with(user("stranger")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.ORDER_NOT_FOUND.getCode()));
        mvc.perform(get("/api/orders/" + order.getId()).with(user("admin").roles("ADMIN")))
                .andExpect(status().isNotFound());
    }

    @Test
    void missingOrDeletedOrderReturns404() throws Exception {
        mvc.perform(get("/api/orders/missing").with(user("owner"))).andExpect(status().isNotFound());
        order.setDeleted(true); em.flush();
        mvc.perform(get("/api/orders/" + order.getId()).with(user("owner"))).andExpect(status().isNotFound());
    }

    @Test
    void deletedCustomerOrdersCannotBeRead() throws Exception {
        owner.setDeleted(true); em.flush();
        mvc.perform(get("/api/orders/" + order.getId()).with(user("owner"))).andExpect(status().isNotFound());
    }

    @Test
    void orderWithoutItemsAndPaymentsReturnsEmptyLists() throws Exception {
        mvc.perform(get("/api/orders/" + order.getId()).with(user("owner")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items").isEmpty())
                .andExpect(jsonPath("$.data.payments").isEmpty()).andExpect(jsonPath("$.data.totalQuantity").value(0))
                .andExpect(jsonPath("$.data.tracking").doesNotExist());
    }

    @Test
    void detailQueryCountDoesNotGrowWithDistinctProducts() throws Exception {
        addItem("ONE"); em.flush(); em.clear();
        var statistics = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        long before = statistics.getPrepareStatementCount();
        mvc.perform(get("/api/orders/" + order.getId()).with(user("owner"))).andExpect(status().isOk());
        long one = statistics.getPrepareStatementCount() - before;
        for (int i = 0; i < 9; i++) addItem("MORE-" + i);
        em.flush(); em.clear();
        before = statistics.getPrepareStatementCount();
        mvc.perform(get("/api/orders/" + order.getId()).with(user("owner"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(10));
        assertThat(statistics.getPrepareStatementCount() - before).isEqualTo(one).isEqualTo(3);
    }

    @Test
    void existingTrackingDataIsNotReadOrExposed() throws Exception {
        Carrier carrier = new Carrier(); carrier.setName("Express"); carrier.setCode("EXP"); em.persist(carrier);
        Shipment shipment = new Shipment(); shipment.setOrder(order); shipment.setCarrier(carrier);
        shipment.setStatus("IN_TRANSIT"); shipment.setTrackingNumber("OLD-TRACKING"); em.persist(shipment);
        TrackingLog log = new TrackingLog(); log.setShipment(shipment); log.setStatus("IN_TRANSIT");
        log.setLocation("North Hub"); log.setOccurredAt(LocalDateTime.now()); em.persist(log);
        em.flush(); em.clear();
        var statistics = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        long before = statistics.getPrepareStatementCount();
        mvc.perform(get("/api/orders/" + order.getId()).with(user("owner")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.tracking").doesNotExist())
                .andExpect(jsonPath("$.data.shipments").doesNotExist())
                .andExpect(jsonPath("$.data.timeline").doesNotExist());
        assertThat(statistics.getPrepareStatementCount() - before).isEqualTo(3);
    }

    @Test
    void readingDetailsDoesNotWriteData() throws Exception {
        em.flush(); em.clear();
        var statistics = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        long updates = statistics.getEntityUpdateCount();
        long inserts = statistics.getEntityInsertCount();
        mvc.perform(get("/api/orders/" + order.getId()).with(user("owner"))).andExpect(status().isOk());
        em.flush();
        assertThat(statistics.getEntityUpdateCount()).isEqualTo(updates);
        assertThat(statistics.getEntityInsertCount()).isEqualTo(inserts);
    }

    OrderItem addItem(String sku) {
        Category category = new Category(); category.setName("Shoes"); em.persist(category);
        Product product = new Product(); product.setName("Runner"); product.setCategory(category);
        product.setProductThumb("/images/runner.png"); em.persist(product);
        ProductVariant variant = new ProductVariant(); variant.setName("Red 42"); variant.setSku(sku);
        variant.setPrice(100L); variant.setProduct(product); variant.setSize("42"); variant.setColor("Red"); em.persist(variant);
        OrderItem item = new OrderItem(); item.setOrder(em.getReference(Order.class, order.getId()));
        item.setProductVariant(variant); item.setQuantity(1); item.setUnitPrice(100L); em.persist(item); return item;
    }
    void payment(long amount, boolean deleted) {
        Payment p = new Payment(); p.setOrder(order); p.setAmount(amount); p.setPaymentMethod("BANK_TRANSFER");
        p.setStatus("PAID"); p.setPaidAt(LocalDateTime.now()); p.setTransactionId("PRIVATE-REFERENCE");
        p.setDeleted(deleted); em.persist(p);
    }
}
