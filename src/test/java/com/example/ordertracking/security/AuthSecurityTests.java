package com.example.ordertracking.security;

import com.example.ordertracking.entity.Role;
import com.example.ordertracking.entity.User;
import com.example.ordertracking.entity.UserRole;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Import(AuthSecurityTests.AdminEndpoint.class)
@Transactional
class AuthSecurityTests {
    private static final String PASSWORD = "Password123!";

    @Autowired private WebApplicationContext context;
    @Autowired private EntityManager entityManager;
    @Autowired private PasswordEncoder passwordEncoder;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void missingCredentialsReturn401() throws Exception {
        mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Basic realm=\"OrderTracking\""))
                .andExpect(jsonPath("$.meta.code").value(401))
                .andExpect(jsonPath("$.meta.message").value("Vui lòng đăng nhập"));
    }

    @Test
    void databaseCredentialsAuthenticateWithBcrypt() throws Exception {
        createUser("USER");
        mockMvc.perform(get("/api/auth/me").with(httpBasic("minh", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.code").value(200))
                .andExpect(jsonPath("$.meta.message").value("Thành công"))
                .andExpect(jsonPath("$.data.username").value("minh"))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist());
    }

    @Test
    void consecutiveRequestsReadTheirOwnUserFromTheSecurityContext() throws Exception {
        createUser("minh", "USER");
        createUser("other_user", "USER");

        mockMvc.perform(get("/api/auth/me").with(httpBasic("minh", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("minh"));
        mockMvc.perform(get("/api/auth/me").with(httpBasic("other_user", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("other_user"));
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/me").with(httpBasic("minh", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("minh"));
    }

    @Test
    void wrongPasswordReturns401() throws Exception {
        createUser("USER");
        mockMvc.perform(get("/api/auth/me").with(httpBasic("minh", "wrong-password")))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Basic realm=\"OrderTracking\""))
                .andExpect(jsonPath("$.meta.code").value(401))
                .andExpect(jsonPath("$.meta.message").value("Vui lòng đăng nhập"));
    }

    @Test
    void deletedUserCannotAuthenticate() throws Exception {
        User user = createUser("USER");
        user.setDeleted(true);
        mockMvc.perform(get("/api/auth/me").with(httpBasic("minh", PASSWORD)))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Basic realm=\"OrderTracking\""))
                .andExpect(jsonPath("$.meta.code").value(401))
                .andExpect(jsonPath("$.meta.message").value("Vui lòng đăng nhập"));
    }

    @Test
    void userCannotAccessAdminEndpoint() throws Exception {
        createUser("USER");
        mockMvc.perform(get("/api/admin/check").with(httpBasic("minh", PASSWORD)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.meta.code").value(403))
                .andExpect(jsonPath("$.meta.message").value("Bạn không có quyền thực hiện yêu cầu này"));
    }

    @Test
    void adminCanAccessAdminEndpoint() throws Exception {
        createUser("ADMIN");
        mockMvc.perform(get("/api/admin/check").with(httpBasic("minh", PASSWORD)))
                .andExpect(status().isOk());
    }

    @Test
    void prefixedRoleAlsoGrantsAdminAccess() throws Exception {
        createUser("ROLE_ADMIN");
        mockMvc.perform(get("/api/admin/check").with(httpBasic("minh", PASSWORD)))
                .andExpect(status().isOk());
    }

    @Test
    void deletedAssignmentDoesNotGrantAdminAccess() throws Exception {
        User user = createUser("ADMIN");
        user.getUserRoles().getFirst().setDeleted(true);
        mockMvc.perform(get("/api/admin/check").with(httpBasic("minh", PASSWORD)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.meta.code").value(403))
                .andExpect(jsonPath("$.meta.message").value("Bạn không có quyền thực hiện yêu cầu này"));
    }

    @Test
    void deletedRoleDoesNotGrantAdminAccess() throws Exception {
        User user = createUser("ADMIN");
        user.getUserRoles().getFirst().getRole().setDeleted(true);
        mockMvc.perform(get("/api/admin/check").with(httpBasic("minh", PASSWORD)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.meta.code").value(403))
                .andExpect(jsonPath("$.meta.message").value("Bạn không có quyền thực hiện yêu cầu này"));
    }

    private User createUser(String roleName) {
        return createUser("minh", roleName);
    }

    private User createUser(String username, String roleName) {
        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(PASSWORD));
        user.setName("Nguyễn Minh");
        user.setEmail(username + "@example.com");
        user.setPhone("0901234567");
        user.setDob(LocalDate.of(2000, 1, 1));
        entityManager.persist(user);

        Role role = new Role();
        role.setName(roleName);
        entityManager.persist(role);

        UserRole link = new UserRole();
        link.setUser(user);
        link.setRole(role);
        entityManager.persist(link);
        entityManager.flush();
        entityManager.clear();
        return entityManager.find(User.class, user.getId());
    }

    // Endpoint chỉ tồn tại trong test để kiểm tra rule /api/admin/**.
    @RestController
    static class AdminEndpoint {
        @GetMapping("/api/admin/check")
        public String check() {
            return "OK";
        }
    }
}
