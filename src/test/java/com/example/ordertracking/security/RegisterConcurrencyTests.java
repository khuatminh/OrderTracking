package com.example.ordertracking.security;

import com.example.ordertracking.dto.auth.RegisterRequest;
import com.example.ordertracking.exception.ApplicationException;
import com.example.ordertracking.service.AuthService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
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

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:register-concurrency;MODE=MySQL;DB_CLOSE_DELAY=-1")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class RegisterConcurrencyTests {
    @Autowired AuthService authService;
    @Autowired EntityManager em;
    @Autowired PlatformTransactionManager transactionManager;

    /** Cả hai request đều qua bước "exists" vì chưa ai commit; unique index ở DB chặn request thứ hai. */
    @Test
    void sameEmailRegisteredTwiceAtOnceCreatesOneAccount() throws Exception {
        String email = "race_" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();
        for (String phone : List.of("0911111111", "0922222222")) {
            futures.add(pool.submit(() -> {
                RegisterRequest request = new RegisterRequest();
                request.setName("Race"); request.setEmail(email); request.setPhone(phone);
                request.setDob(LocalDate.of(2000, 1, 1)); request.setPassword("Secret123");
                start.await();
                try {
                    authService.register(request);
                    return "201";
                } catch (ApplicationException e) {
                    return String.valueOf(e.getHttpStatus());
                }
            }));
        }
        start.countDown();
        List<String> results = new ArrayList<>();
        for (Future<String> future : futures) {
            results.add(future.get(30, TimeUnit.SECONDS));
        }
        pool.shutdownNow();

        assertThat(results).containsExactlyInAnyOrder("201", "409");
        new TransactionTemplate(transactionManager).executeWithoutResult(s ->
                assertThat(em.createQuery("select count(u) from User u where u.username = :e", Long.class)
                        .setParameter("e", email).getSingleResult()).isEqualTo(1));
    }
}
