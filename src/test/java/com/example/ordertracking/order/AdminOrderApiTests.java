package com.example.ordertracking.order;

import com.example.ordertracking.entity.*;
import com.example.ordertracking.exception.ApplicationErrors;
import jakarta.persistence.EntityManager;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AdminOrderApiTests {
    @Autowired WebApplicationContext context;
    @Autowired EntityManager em;
    MockMvc mvc;
    Order order;
    ProductVariant variant;
    Inventory inventory;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        User owner = new User(); owner.setUsername("buyer"); owner.setName("Nguyễn Văn An");
        owner.setEmail("buyer@example.com"); owner.setPhone("0901234567");
        owner.setDob(LocalDate.of(2000, 1, 1)); em.persist(owner);

        Category category = new Category(); category.setName("Màn hình"); em.persist(category);
        Product product = new Product(); product.setName("Dell UltraSharp 27"); product.setCategory(category);
        em.persist(product);
        variant = new ProductVariant(); variant.setName("27 inch"); variant.setSku("DELL-U27");
        variant.setPrice(1_000_000L); variant.setProduct(product); em.persist(variant);
        // Giả lập sau checkout: tồn còn 5, đơn đang giữ 3 cái.
        inventory = new Inventory(); inventory.setProductVariant(variant); inventory.setQuantityInStock(5);
        em.persist(inventory);

        order = new Order(); order.setUser(owner); order.setStatus("PENDING");
        order.setSubtotalAmount(3_000_000L); order.setDiscountAmount(0L);
        order.setShippingFee(30_000L); order.setTotalAmount(3_030_000L);
        order.setRecipientName("Nguyễn Văn An"); order.setRecipientPhone("0901234567");
        order.setShippingAddress("242 Cầu Giấy, Hà Nội"); em.persist(order);

        OrderItem item = new OrderItem(); item.setOrder(order); item.setProductVariant(variant);
        item.setQuantity(3); item.setUnitPrice(1_000_000L); em.persist(item);
        em.flush();
    }

    @Test
    void confirmMovesPendingToConfirmedWithoutTouchingStock() throws Exception {
        mvc.perform(patch(url("confirm")).with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.code").value(200))
                .andExpect(jsonPath("$.data.id").value(order.getId()))
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));
        em.flush(); em.clear();
        assertThat(em.find(Order.class, order.getId()).getStatus()).isEqualTo("CONFIRMED");
        assertThat(em.find(Inventory.class, inventory.getId()).getQuantityInStock()).isEqualTo(5);
    }

    @Test
    void rejectRestoresStockAndMarksPaidPaymentForRefund() throws Exception {
        Payment paid = payment("PAID");
        mvc.perform(patch(url("reject")).with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"));
        em.flush(); em.clear();
        assertThat(em.find(Inventory.class, inventory.getId()).getQuantityInStock()).isEqualTo(8);
        assertThat(em.find(Payment.class, paid.getId()).getStatus()).isEqualTo("REFUND_PENDING");
    }

    @Test
    void rejectCancelsUnpaidPayment() throws Exception {
        Payment cod = payment("PENDING");
        mvc.perform(patch(url("reject")).with(admin())).andExpect(status().isOk());
        em.flush(); em.clear();
        assertThat(em.find(Payment.class, cod.getId()).getStatus()).isEqualTo("CANCELLED");
    }

    @Test
    void rejectingTwiceDoesNotRestoreStockTwice() throws Exception {
        mvc.perform(patch(url("reject")).with(admin())).andExpect(status().isOk());
        mvc.perform(patch(url("reject")).with(admin()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.ORDER_STATUS_INVALID.getCode()));
        em.flush(); em.clear();
        assertThat(em.find(Inventory.class, inventory.getId()).getQuantityInStock()).isEqualTo(8);
    }

    @Test
    void cannotRejectConfirmedOrConfirmRejectedOrder() throws Exception {
        mvc.perform(patch(url("confirm")).with(admin())).andExpect(status().isOk());
        mvc.perform(patch(url("reject")).with(admin())).andExpect(status().isConflict());
        mvc.perform(patch(url("confirm")).with(admin())).andExpect(status().isConflict());
    }

    @Test
    void rejectCreatesInventoryRowWhenOldRowWasDeleted() throws Exception {
        inventory.setDeleted(true); em.flush();
        mvc.perform(patch(url("reject")).with(admin())).andExpect(status().isOk());
        em.flush(); em.clear();
        Long active = em.createQuery("""
                select sum(i.quantityInStock) from Inventory i
                where i.productVariant.id = :id and i.deleted = false""", Long.class)
                .setParameter("id", variant.getId()).getSingleResult();
        assertThat(active).isEqualTo(3);
    }

    @Test
    void missingOrDeletedOrderReturns404() throws Exception {
        mvc.perform(patch("/api/admin/orders/missing/confirm").with(admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.ORDER_NOT_FOUND.getCode()));
        order.setDeleted(true); em.flush();
        mvc.perform(patch(url("reject")).with(admin())).andExpect(status().isNotFound());
    }

    @Test
    void onlyAdminCanChangeOrderStatus() throws Exception {
        mvc.perform(patch(url("confirm"))).andExpect(status().isUnauthorized());
        mvc.perform(patch(url("confirm")).with(user("buyer"))).andExpect(status().isForbidden());
        mvc.perform(patch(url("reject")).with(user("buyer"))).andExpect(status().isForbidden());
        em.flush(); em.clear();
        assertThat(em.find(Order.class, order.getId()).getStatus()).isEqualTo("PENDING");
    }

    private String url(String action) {
        return "/api/admin/orders/" + order.getId() + "/" + action;
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor admin() {
        return user("admin").roles("ADMIN");
    }

    private Payment payment(String status) {
        Payment payment = new Payment(); payment.setOrder(order); payment.setPaymentMethod("BANK_TRANSFER");
        payment.setAmount(order.getTotalAmount()); payment.setStatus(status);
        em.persist(payment); em.flush();
        return payment;
    }
}
