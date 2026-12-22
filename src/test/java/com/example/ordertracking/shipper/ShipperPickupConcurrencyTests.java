package com.example.ordertracking.shipper;

import com.example.ordertracking.entity.*;
import com.example.ordertracking.exception.ApplicationException;
import com.example.ordertracking.service.ShipperService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:shipper-pickup;MODE=MySQL;DB_CLOSE_DELAY=-1")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ShipperPickupConcurrencyTests {
    @Autowired EntityManager em;
    @Autowired ShipperService service;
    @Autowired PlatformTransactionManager transactionManager;

    @Test
    void twoShippersScanningTheSameOrderOnlyOneGetsIt() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        List<String> shippers = List.of("s1_" + suffix, "s2_" + suffix);
        String orderId = new TransactionTemplate(transactionManager).execute(s -> {
            User buyer = user("b_" + suffix);
            shippers.forEach(this::user);
            Carrier carrier = new Carrier(); carrier.setName("Express"); carrier.setCode("EXP");
            carrier.setIsActive(true); em.persist(carrier);
            Order order = new Order(); order.setUser(buyer); order.setStatus("CONFIRMED");
            order.setSubtotalAmount(1L); order.setDiscountAmount(0L); order.setShippingFee(0L);
            order.setTotalAmount(1L); order.setRecipientName("B"); order.setRecipientPhone("0901234567");
            order.setShippingAddress("Hà Nội"); em.persist(order);
            return order.getId();
        });

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();
        for (String shipper : shippers) {
            futures.add(pool.submit(() -> {
                SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                        shipper, null, List.of(new SimpleGrantedAuthority("ROLE_SHIPPER"))));
                try {
                    start.await();
                    return service.pickup(orderId).getStatus();
                } catch (ApplicationException e) {
                    return String.valueOf(e.getHttpStatus());
                } finally {
                    SecurityContextHolder.clearContext();
                }
            }));
        }
        start.countDown();
        List<String> results = new ArrayList<>();
        for (Future<String> future : futures) {
            results.add(future.get(30, TimeUnit.SECONDS));
        }
        pool.shutdownNow();

        assertThat(results).containsExactlyInAnyOrder("PICKED_UP", "409");
        new TransactionTemplate(transactionManager).executeWithoutResult(s -> {
            Long shipments = em.createQuery("select count(s) from Shipment s where s.order.id = :id", Long.class)
                    .setParameter("id", orderId).getSingleResult();
            assertThat(shipments).isEqualTo(1);
            assertThat(em.find(Order.class, orderId).getStatus()).isEqualTo("SHIPPING");
        });
    }

    private User user(String username) {
        User user = new User(); user.setUsername(username); user.setName(username);
        user.setEmail(username + "@example.com"); user.setPhone("0901234567");
        user.setDob(LocalDate.of(2000, 1, 1)); em.persist(user);
        return user;
    }
}
