package com.example.ordertracking.security;

import com.example.ordertracking.entity.PasswordResetToken;
import com.example.ordertracking.entity.Role;
import com.example.ordertracking.entity.User;
import com.example.ordertracking.entity.UserRole;
import com.example.ordertracking.exception.ApplicationErrors;
import com.example.ordertracking.service.PasswordResetNotifier;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Import(AuthApiTests.CapturingNotifierConfig.class)
@Transactional
class AuthApiTests {
    static final String REGISTER = """
            {"name":"Nguyễn Minh","email":"Minh@Example.com","phone":"0912345678",
             "dob":"2000-01-01","password":"Secret123"}""";

    @Autowired WebApplicationContext context;
    @Autowired EntityManager em;
    @Autowired PasswordEncoder encoder;
    @Autowired CapturingNotifier notifier;
    MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        notifier.tokens.clear();
    }

    // ---------- Đăng ký ----------

    @Test
    void registerCreatesCustomerAccountWithoutExposingPassword() throws Exception {
        post("/api/auth/register", REGISTER)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.meta.code").value(201))
                .andExpect(jsonPath("$.data.username").value("minh@example.com"))
                .andExpect(jsonPath("$.data.email").value("minh@example.com"))
                .andExpect(jsonPath("$.data.roles[0]").value("USER"))
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist());
        em.flush(); em.clear();
        User saved = em.createQuery("select u from User u where u.username = 'minh@example.com'", User.class)
                .getSingleResult();
        assertThat(saved.getPasswordHash()).startsWith("$2").isNotEqualTo("Secret123");
    }

    @Test
    void duplicateEmailOrPhoneReturns409() throws Exception {
        post("/api/auth/register", REGISTER).andExpect(status().isCreated());
        post("/api/auth/register", REGISTER.replace("0912345678", "0999999999"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.ACCOUNT_EXISTS.getCode()));
        post("/api/auth/register", REGISTER.replace("Minh@Example.com", "other@example.com"))
                .andExpect(status().isConflict());
    }

    @Test
    void registerValidatesInput() throws Exception {
        post("/api/auth/register", REGISTER.replace("Secret123", "short1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.meta.errors[0].field").value("password"));
        post("/api/auth/register", REGISTER.replace("Secret123", "onlyletters"))
                .andExpect(status().isBadRequest());
        post("/api/auth/register", REGISTER.replace("Minh@Example.com", "not-an-email"))
                .andExpect(status().isBadRequest());
        post("/api/auth/register", REGISTER.replace("0912345678", "12345"))
                .andExpect(status().isBadRequest());
        post("/api/auth/register", "{}").andExpect(status().isBadRequest());
    }

    // ---------- Đăng nhập (không có token, dùng tiếp Basic Auth) ----------

    @Test
    void loginByEmailOrPhoneReturnsAccountThenBasicAuthWorks() throws Exception {
        post("/api/auth/register", REGISTER).andExpect(status().isCreated());
        login("{\"login\":\"MINH@example.com\",\"password\":\"Secret123\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("minh@example.com"))
                .andExpect(jsonPath("$.data.name").value("Nguyễn Minh"))
                .andExpect(jsonPath("$.data.roles[0]").value("USER"))
                .andExpect(jsonPath("$.data.accessToken").doesNotExist());
        login("{\"login\":\"0912345678\",\"password\":\"Secret123\"}").andExpect(status().isOk());

        // Tài khoản vừa đăng ký dùng được ngay với Basic Auth (username trả về + mật khẩu).
        em.flush();
        mvc.perform(get("/api/auth/me").with(httpBasic("minh@example.com", "Secret123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("minh@example.com"));
    }

    @Test
    void wrongPasswordAndUnknownAccountGiveTheSameError() throws Exception {
        post("/api/auth/register", REGISTER).andExpect(status().isCreated());
        login("{\"login\":\"minh@example.com\",\"password\":\"Wrong1234\"}")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.LOGIN_FAILED.getCode()))
                .andExpect(jsonPath("$.meta.message").value("Sai tài khoản hoặc mật khẩu"));
        login("{\"login\":\"nobody@example.com\",\"password\":\"Secret123\"}")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.meta.message").value("Sai tài khoản hoặc mật khẩu"));
        login("{\"login\":\"\",\"password\":\"\"}").andExpect(status().isBadRequest());
    }

    @Test
    void roleTabMustMatchAccountRoles() throws Exception {
        createUser("admin_x", "ADMIN");
        login("{\"login\":\"admin_x\",\"password\":\"Secret123\",\"role\":\"ADMIN\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roles", hasItem("ADMIN")));
        login("{\"login\":\"admin_x\",\"password\":\"Secret123\",\"role\":\"SHIPPER\"}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.LOGIN_ROLE_MISMATCH.getCode()));
    }

    @Test
    void bearerTokenIsNotAccepted() throws Exception {
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer anything"))
                .andExpect(status().isUnauthorized());
    }

    // ---------- Quên / đặt lại mật khẩu ----------

    @Test
    void forgotPasswordAnswersTheSameForUnknownEmail() throws Exception {
        post("/api/auth/register", REGISTER).andExpect(status().isCreated());
        String known = post("/api/auth/forgot-password", "{\"email\":\"minh@example.com\"}")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String unknown = post("/api/auth/forgot-password", "{\"email\":\"nobody@example.com\"}")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(unknown).isEqualTo(known);
        assertThat(notifier.tokens).hasSize(1);
    }

    @Test
    void resetPasswordWithTokenChangesPasswordOnce() throws Exception {
        post("/api/auth/register", REGISTER).andExpect(status().isCreated());
        post("/api/auth/forgot-password", "{\"email\":\"minh@example.com\"}").andExpect(status().isOk());
        String token = notifier.tokens.get(0);
        // DB chỉ lưu hash, không lưu token gốc.
        assertThat(em.createQuery("select count(t) from PasswordResetToken t where t.tokenHash = :t", Long.class)
                .setParameter("t", token).getSingleResult()).isZero();

        String body = "{\"token\":\"" + token + "\",\"newPassword\":\"NewSecret456\"}";
        post("/api/auth/reset-password", body).andExpect(status().isOk());
        login("{\"login\":\"minh@example.com\",\"password\":\"NewSecret456\"}").andExpect(status().isOk());
        login("{\"login\":\"minh@example.com\",\"password\":\"Secret123\"}").andExpect(status().isUnauthorized());
        post("/api/auth/reset-password", body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.meta.code").value(ApplicationErrors.RESET_TOKEN_INVALID.getCode()));
    }

    @Test
    void newRequestInvalidatesOldTokenAndExpiredTokenIsRejected() throws Exception {
        post("/api/auth/register", REGISTER).andExpect(status().isCreated());
        post("/api/auth/forgot-password", "{\"email\":\"minh@example.com\"}");
        post("/api/auth/forgot-password", "{\"email\":\"minh@example.com\"}");
        String old = notifier.tokens.get(0);
        String latest = notifier.tokens.get(1);
        post("/api/auth/reset-password", "{\"token\":\"" + old + "\",\"newPassword\":\"NewSecret456\"}")
                .andExpect(status().isBadRequest());

        em.flush();
        em.createQuery("update PasswordResetToken t set t.expiresAt = :past")
                .setParameter("past", LocalDateTime.now().minusMinutes(1)).executeUpdate();
        em.clear(); // bulk UPDATE không cập nhật entity đang nằm trong persistence context
        post("/api/auth/reset-password", "{\"token\":\"" + latest + "\",\"newPassword\":\"NewSecret456\"}")
                .andExpect(status().isBadRequest());
        post("/api/auth/reset-password", "{\"token\":\"made-up\",\"newPassword\":\"NewSecret456\"}")
                .andExpect(status().isBadRequest());
        post("/api/auth/reset-password", "{\"token\":\"" + latest + "\",\"newPassword\":\"weak\"}")
                .andExpect(status().isBadRequest());
    }

    // ---------- helpers ----------

    private ResultActions post(String url, String json) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(url)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions login(String json) throws Exception {
        return post("/api/auth/login", json);
    }

    private void createUser(String username, String roleName) {
        Role role = em.createQuery("select r from Role r where r.name = :n", Role.class)
                .setParameter("n", roleName).getResultStream().findFirst().orElseGet(() -> {
                    Role r = new Role(); r.setName(roleName); em.persist(r); return r;
                });
        User user = new User(); user.setUsername(username); user.setName(username);
        user.setEmail(username + "@example.com"); user.setPhone("09" + Math.abs(username.hashCode() % 100000000));
        user.setDob(LocalDate.of(2000, 1, 1)); user.setPasswordHash(encoder.encode("Secret123"));
        em.persist(user);
        UserRole userRole = new UserRole(); userRole.setUser(user); userRole.setRole(role); em.persist(userRole);
        em.flush(); em.clear();
    }

    static class CapturingNotifier implements PasswordResetNotifier {
        final List<String> tokens = new ArrayList<>();

        @Override
        public void send(User user, String rawToken, LocalDateTime expiresAt) {
            tokens.add(rawToken);
        }
    }

    @TestConfiguration
    static class CapturingNotifierConfig {
        @Bean
        @Primary
        CapturingNotifier capturingNotifier() {
            return new CapturingNotifier();
        }
    }
}
