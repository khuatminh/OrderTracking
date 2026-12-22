package com.example.ordertracking.order;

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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@ActiveProfiles("test")
@Transactional
class OrderTrackingApiTests {
    @Autowired WebApplicationContext context;
    @Autowired EntityManager em;
    MockMvc mvc;
    Order order;
    Carrier carrier;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        User owner = new User(); owner.setUsername("owner"); owner.setName("Jane Doe");
        owner.setEmail("owner@example.com"); owner.setPhone("0901234567");
        owner.setDob(LocalDate.of(2000, 1, 1)); em.persist(owner);
        order = new Order(); order.setUser(owner); order.setStatus("SHIPPING");
        order.setSubtotalAmount(100L); order.setDiscountAmount(0L); order.setShippingFee(0L);
        order.setTotalAmount(100L); order.setRecipientName("Jane Doe"); order.setRecipientPhone("0901234567");
        order.setShippingAddress("123 Logistics Way"); em.persist(order);
        carrier = new Carrier(); carrier.setName("Standard Express"); carrier.setCode("STD");
        carrier.setPhoneNumber("1900 1234"); em.persist(carrier);
        em.flush();
    }

    @Test
    void returnsShipmentAndTimelineNewestFirst() throws Exception {
        Shipment shipment = shipment("TRACK-1", LocalDateTime.now().plusDays(2), null);
        log(shipment, "PICKED_UP", "Kho Quận 7", LocalDateTime.now().minusDays(1));
        log(shipment, "AT_SORT_FACILITY", "North Hub", LocalDateTime.now().minusHours(1));
        em.flush(); em.clear();

        mvc.perform(get(url()).with(user("owner")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.code").value(200))
                .andExpect(jsonPath("$.data.orderId").value(order.getId()))
                .andExpect(jsonPath("$.data.orderStatus").value("SHIPPING"))
                .andExpect(jsonPath("$.data.trackingNumber").value("TRACK-1"))
                .andExpect(jsonPath("$.data.shipmentStatus").value("IN_TRANSIT"))
                .andExpect(jsonPath("$.data.carrierName").value("Standard Express"))
                .andExpect(jsonPath("$.data.carrierPhone").value("1900 1234"))
                .andExpect(jsonPath("$.data.daysRemaining").value(2))
                .andExpect(jsonPath("$.data.currentLocation").value("North Hub"))
                .andExpect(jsonPath("$.data.timeline.length()").value(3))
                .andExpect(jsonPath("$.data.timeline[0].status").value("AT_SORT_FACILITY"))
                .andExpect(jsonPath("$.data.timeline[0].actor").value("system")) // JPA Auditing ghi created_by = người đang thao tác; không đăng nhập thì là "system"
                .andExpect(jsonPath("$.data.timeline[1].status").value("PICKED_UP"))
                .andExpect(jsonPath("$.data.timeline[2].status").value("ORDER_PLACED"));
    }

    @Test
    void orderWithoutShipmentOnlyHasOrderPlacedEvent() throws Exception {
        mvc.perform(get(url()).with(user("owner")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.trackingNumber").doesNotExist())
                .andExpect(jsonPath("$.data.daysRemaining").doesNotExist())
                .andExpect(jsonPath("$.data.currentLocation").doesNotExist())
                .andExpect(jsonPath("$.data.timeline.length()").value(1))
                .andExpect(jsonPath("$.data.timeline[0].status").value("ORDER_PLACED"));
    }

    @Test
    void hidesDeletedLogs() throws Exception {
        Shipment shipment = shipment("NEW", null, null);
        TrackingLog hidden = log(shipment, "PICKED_UP", "Đã xóa", LocalDateTime.now());
        hidden.setDeleted(true);
        log(shipment, "IN_TRANSIT", null, LocalDateTime.now().minusMinutes(5));
        em.flush(); em.clear();

        mvc.perform(get(url()).with(user("owner")))
                .andExpect(jsonPath("$.data.trackingNumber").value("NEW"))
                .andExpect(jsonPath("$.data.timeline.length()").value(2))
                .andExpect(jsonPath("$.data.timeline[0].status").value("IN_TRANSIT"))
                // Mốc mới nhất không ghi vị trí và không có mốc nào khác có vị trí.
                .andExpect(jsonPath("$.data.currentLocation").doesNotExist());
    }

    @Test
    void secondShipmentForSameOrderIsRejectedByDatabase() {
        shipment("FIRST", null, null);
        em.flush();
        shipment("SECOND", null, null);
        assertThatThrownBy(() -> em.flush()).isInstanceOf(org.hibernate.exception.ConstraintViolationException.class);
    }

    @Test
    void deliveredOrOverdueShipmentHasNoNegativeDaysRemaining() throws Exception {
        Shipment shipment = shipment("LATE", LocalDateTime.now().minusDays(3), null);
        em.flush(); em.clear();
        mvc.perform(get(url()).with(user("owner"))).andExpect(jsonPath("$.data.daysRemaining").value(0));

        Shipment delivered = em.find(Shipment.class, shipment.getId());
        delivered.setDeliveredAt(LocalDateTime.now());
        em.flush(); em.clear();
        mvc.perform(get(url()).with(user("owner"))).andExpect(jsonPath("$.data.daysRemaining").doesNotExist());
    }

    @Test
    void onlyOwnerCanReadTracking() throws Exception {
        mvc.perform(get(url())).andExpect(status().isUnauthorized());
        mvc.perform(get(url()).with(user("stranger")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.ORDER_NOT_FOUND.getCode()));
        mvc.perform(get("/api/orders/missing/tracking").with(user("owner"))).andExpect(status().isNotFound());
    }

    @Test
    void queryCountDoesNotGrowWithNumberOfLogs() throws Exception {
        Shipment shipment = shipment("Q", null, null);
        for (int i = 0; i < 10; i++) log(shipment, "IN_TRANSIT", "Hub " + i, LocalDateTime.now().minusHours(i));
        em.flush(); em.clear();
        var statistics = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        long before = statistics.getPrepareStatementCount();
        mvc.perform(get(url()).with(user("owner"))).andExpect(jsonPath("$.data.timeline.length()").value(11));
        // order + shipment (kèm carrier) + logs
        assertThat(statistics.getPrepareStatementCount() - before).isEqualTo(3);
    }

    private String url() {
        return "/api/orders/" + order.getId() + "/tracking";
    }

    private Shipment shipment(String trackingNumber, LocalDateTime estimated, LocalDateTime delivered) {
        Shipment shipment = new Shipment(); shipment.setOrder(order); shipment.setCarrier(carrier);
        shipment.setStatus("IN_TRANSIT"); shipment.setTrackingNumber(trackingNumber);
        shipment.setEstimatedDeliveryAt(estimated); shipment.setDeliveredAt(delivered);
        em.persist(shipment);
        return shipment;
    }

    private TrackingLog log(Shipment shipment, String status, String location, LocalDateTime at) {
        TrackingLog log = new TrackingLog(); log.setShipment(shipment); log.setStatus(status);
        log.setLocation(location); log.setOccurredAt(at);
        em.persist(log);
        return log;
    }
}
