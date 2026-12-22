package com.example.ordertracking.order;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:order-tracking-sample-data;MODE=MySQL;DB_CLOSE_DELAY=-1")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Transactional
class OrderTrackingSampleDataTests {
    private static final String SHIPPING = "70000000-0000-4000-8000-000000000701";
    @Autowired WebApplicationContext context;
    @Autowired DataSource dataSource;
    @Autowired EntityManager em;
    private MockMvc mvc;

    @BeforeEach
    void setup() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        executeSeed("seed.sql");
        executeSeed("seed-order-tracking.sql");
    }

    @Test
    void suppliedCredentialsAndShippingRequestsWorkWithTheSeed() throws Exception {
        mvc.perform(get("/api/auth/me").with(httpBasic("user_demo", "User123!")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.username").value("user_demo"));
        mvc.perform(get("/api/orders/" + SHIPPING).with(httpBasic("user_demo", "User123!")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("SHIPPING"))
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.totalQuantity").value(3))
                .andExpect(jsonPath("$.data.subtotalAmount").value(3270000))
                .andExpect(jsonPath("$.data.discountAmount").value(163500))
                .andExpect(jsonPath("$.data.totalAmount").value(3136500))
                .andExpect(jsonPath("$.data.payments[0].status").value("PAID"));
        mvc.perform(get("/api/orders/" + SHIPPING).with(httpBasic("user_demo", "User123!")))
                .andExpect(jsonPath("$.data.tracking").doesNotExist());
    }

    @Test
    void otherThreeScenariosReturnExpectedResponses() throws Exception {
        mvc.perform(get("/api/orders/70000000-0000-4000-8000-000000000702").with(httpBasic("user_demo", "User123!")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.payments").isEmpty())
                .andExpect(jsonPath("$.data.tracking").doesNotExist());
        mvc.perform(get("/api/orders/70000000-0000-4000-8000-000000000703").with(httpBasic("user_demo", "User123!")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("DELIVERED"))
                .andExpect(jsonPath("$.data.tracking").doesNotExist());
        mvc.perform(get("/api/orders/70000000-0000-4000-8000-000000000704").with(httpBasic("user_demo", "User123!")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.tracking").doesNotExist());
    }

    @Test
    void samplesForMissingAuthenticationAndForeignOrderReturn401And404() throws Exception {
        mvc.perform(get("/api/orders/" + SHIPPING)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/orders/" + SHIPPING).with(httpBasic("admin_demo", "Admin123!")))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.meta.code").value(404003));
        mvc.perform(get("/api/orders/70000000-0000-4000-8000-000000000799").with(httpBasic("user_demo", "User123!")))
                .andExpect(status().isNotFound());
    }

    @Test
    void runningSeedAgainDoesNotDuplicateRowsOrResetExistingState() throws Exception {
        em.createNativeQuery("update orders set status = 'DELIVERED' where id = :id")
                .setParameter("id", SHIPPING).executeUpdate();
        executeSeed("seed.sql");
        executeSeed("seed-order-tracking.sql");
        assertThat(em.createQuery("select count(o) from Order o", Long.class).getSingleResult()).isEqualTo(4);
        assertThat(em.createQuery("select count(i) from OrderItem i", Long.class).getSingleResult()).isEqualTo(5);
        assertThat(em.createNativeQuery("select status from orders where id = :id")
                .setParameter("id", SHIPPING).getSingleResult()).isEqualTo("DELIVERED");
    }

    private void executeSeed(String filename) throws Exception {
        StringBuilder sql = new StringBuilder();
        for (String line : Files.readAllLines(Path.of(filename), StandardCharsets.UTF_8)) {
            String trimmed = line.trim().toUpperCase(Locale.ROOT);
            // H2 already uses the isolated test schema and a test transaction.
            // Execute the actual INSERT/SELECT SQL; omit only MySQL session/transaction directives.
            if (trimmed.startsWith("USE ") || trimmed.startsWith("SET NAMES ")
                    || trimmed.equals("START TRANSACTION;") || trimmed.equals("COMMIT;")) {
                continue;
            }
            sql.append(line).append('\n');
        }
        new ResourceDatabasePopulator(new ByteArrayResource(sql.toString().getBytes(StandardCharsets.UTF_8)))
                .execute(dataSource);
    }
}
