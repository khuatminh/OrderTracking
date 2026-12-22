package com.example.ordertracking.dashboard;

import com.example.ordertracking.entity.*;
import com.example.ordertracking.exception.ApplicationErrors;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Dữ liệu đặt vào năm 2020 để không lẫn với dữ liệu "hôm nay" của các test khác dùng chung H2. */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@ActiveProfiles("test")
@Transactional
class AdminDashboardApiTests {
    static final String MARCH = "/api/admin/dashboard/stats?from=2020-03-01&to=2020-03-31";

    @Autowired WebApplicationContext context;
    @Autowired EntityManager em;
    MockMvc mvc;
    User buyer;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        buyer = new User(); buyer.setUsername("buyer"); buyer.setName("Buyer");
        buyer.setEmail("buyer@example.com"); buyer.setPhone("0901234567");
        buyer.setDob(LocalDate.of(2000, 1, 1)); em.persist(buyer);
    }

    @Test
    void countsOrdersByStatusAndRevenueWithGrowth() throws Exception {
        order("DELIVERED", 1000, LocalDateTime.of(2020, 3, 5, 10, 0));
        order("DELIVERED", 500, LocalDateTime.of(2020, 3, 31, 23, 59, 59));   // giây cuối của kỳ vẫn được tính
        order("PENDING", 300, LocalDateTime.of(2020, 3, 1, 0, 0));
        order("SHIPPING", 200, LocalDateTime.of(2020, 3, 10, 8, 0));
        order("DELIVERED", 999, LocalDateTime.of(2020, 4, 1, 0, 0));          // ngoài kỳ
        order("DELIVERED", 1000, LocalDateTime.of(2020, 2, 15, 12, 0));       // kỳ trước (31 ngày liền trước)
        Order deleted = order("DELIVERED", 5000, LocalDateTime.of(2020, 3, 6, 0, 0));
        deleted.setDeleted(true);
        em.flush();

        mvc.perform(get(MARCH).with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.from").value("2020-03-01"))
                .andExpect(jsonPath("$.data.to").value("2020-03-31"))
                .andExpect(jsonPath("$.data.totalOrders").value(4))
                .andExpect(jsonPath("$.data.ordersByStatus.DELIVERED").value(2))
                .andExpect(jsonPath("$.data.ordersByStatus.PENDING").value(1))
                .andExpect(jsonPath("$.data.ordersByStatus.SHIPPING").value(1))
                .andExpect(jsonPath("$.data.ordersByStatus.CONFIRMED").value(0))
                .andExpect(jsonPath("$.data.ordersByStatus.REJECTED").value(0))
                .andExpect(jsonPath("$.data.revenue").value(1500))
                .andExpect(jsonPath("$.data.previousRevenue").value(1000))
                .andExpect(jsonPath("$.data.revenueGrowthPercent").value(50.0))
                .andExpect(jsonPath("$.data.currency").value("VND"));
    }

    @Test
    void carrierDistributionAndFailureRate() throws Exception {
        Carrier fast = carrier("SwiftExpress");
        Carrier slow = carrier("Global Freight");
        LocalDateTime march = LocalDateTime.of(2020, 3, 10, 9, 0);
        shipment(fast, "DELIVERED", march);
        shipment(fast, "FAILED", march);
        shipment(slow, "IN_TRANSIT", march);
        shipment(slow, "FAILED", LocalDateTime.of(2020, 5, 1, 0, 0)); // ngoài kỳ
        em.flush();

        mvc.perform(get(MARCH).with(admin()))
                .andExpect(jsonPath("$.data.totalShipments").value(3))
                .andExpect(jsonPath("$.data.failedShipments").value(1))
                .andExpect(jsonPath("$.data.failureRatePercent").value(33.3))
                .andExpect(jsonPath("$.data.carriers.length()").value(2))
                .andExpect(jsonPath("$.data.carriers[0].carrierName").value("SwiftExpress"))
                .andExpect(jsonPath("$.data.carriers[0].shipments").value(2))
                .andExpect(jsonPath("$.data.carriers[0].failedShipments").value(1))
                .andExpect(jsonPath("$.data.carriers[0].percent").value(66.7))
                .andExpect(jsonPath("$.data.carriers[1].carrierName").value("Global Freight"))
                .andExpect(jsonPath("$.data.carriers[1].percent").value(33.3));
    }

    @Test
    void emptyRangeReturnsZerosWithoutDividingByZero() throws Exception {
        mvc.perform(get("/api/admin/dashboard/stats?from=2019-01-01&to=2019-01-01").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalOrders").value(0))
                .andExpect(jsonPath("$.data.ordersByStatus.PENDING").value(0))
                .andExpect(jsonPath("$.data.revenue").value(0))
                .andExpect(jsonPath("$.data.revenueGrowthPercent").doesNotExist())
                .andExpect(jsonPath("$.data.failureRatePercent").value(0.0))
                .andExpect(jsonPath("$.data.carriers").isEmpty());
    }

    @Test
    void defaultRangeIsMonthToDate() throws Exception {
        LocalDate today = LocalDate.now();
        mvc.perform(get("/api/admin/dashboard/stats").with(admin()))
                .andExpect(jsonPath("$.data.from").value(today.withDayOfMonth(1).toString()))
                .andExpect(jsonPath("$.data.to").value(today.toString()));
    }

    @Test
    void invalidRangeReturns400() throws Exception {
        mvc.perform(get("/api/admin/dashboard/stats?from=2020-03-31&to=2020-03-01").with(admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.DATE_RANGE_INVALID.getCode()));
        mvc.perform(get("/api/admin/dashboard/stats?from=2018-01-01&to=2020-01-01").with(admin()))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/dashboard/stats?from=31-03-2020").with(admin()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyAdminCanReadDashboard() throws Exception {
        mvc.perform(get(MARCH)).andExpect(status().isUnauthorized());
        mvc.perform(get(MARCH).with(user("buyer"))).andExpect(status().isForbidden());
        mvc.perform(get(MARCH).with(user("shipper").roles("SHIPPER"))).andExpect(status().isForbidden());
    }

    @Test
    void usesThreeQueriesRegardlessOfDataSize() throws Exception {
        Carrier carrier = carrier("C");
        for (int i = 0; i < 20; i++) {
            order(i % 2 == 0 ? "DELIVERED" : "PENDING", 100, LocalDateTime.of(2020, 3, 1 + i, 9, 0));
            shipment(carrier, "IN_TRANSIT", LocalDateTime.of(2020, 3, 1 + i, 9, 0));
        }
        em.flush(); em.clear();
        var statistics = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        long before = statistics.getPrepareStatementCount();
        mvc.perform(get(MARCH).with(admin())).andExpect(jsonPath("$.data.totalOrders").value(20));
        assertThat(statistics.getPrepareStatementCount() - before).isEqualTo(3);
    }

    private static RequestPostProcessor admin() {
        return user("admin").roles("ADMIN");
    }

    private Order order(String status, long total, LocalDateTime createdAt) {
        Order order = new Order(); order.setUser(buyer); order.setStatus(status);
        order.setSubtotalAmount(total); order.setDiscountAmount(0L); order.setShippingFee(0L);
        order.setTotalAmount(total); order.setRecipientName("Buyer"); order.setRecipientPhone("0901234567");
        order.setShippingAddress("Hà Nội"); em.persist(order); em.flush();
        setCreatedAt("orders", order.getId(), createdAt);
        return order;
    }

    private Carrier carrier(String name) {
        Carrier carrier = new Carrier(); carrier.setName(name); carrier.setCode(name.toUpperCase());
        carrier.setIsActive(true); em.persist(carrier);
        return carrier;
    }

    private void shipment(Carrier carrier, String status, LocalDateTime createdAt) {
        Order order = order("SHIPPING", 1, LocalDateTime.of(2010, 1, 1, 0, 0));
        Shipment shipment = new Shipment(); shipment.setOrder(order); shipment.setCarrier(carrier);
        shipment.setStatus(status); shipment.setTrackingNumber("T-" + java.util.UUID.randomUUID());
        em.persist(shipment); em.flush();
        setCreatedAt("shipments", shipment.getId(), createdAt);
    }

    /** created_at do JPA Auditing tự điền và không cho update qua entity, nên đặt bằng SQL. */
    private void setCreatedAt(String table, String id, LocalDateTime createdAt) {
        em.createNativeQuery("update " + table + " set created_at = ?1 where id = ?2")
                .setParameter(1, createdAt).setParameter(2, id).executeUpdate();
    }
}
