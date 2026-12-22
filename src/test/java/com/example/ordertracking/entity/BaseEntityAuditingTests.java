package com.example.ordertracking.entity;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class BaseEntityAuditingTests {

    @Autowired
    private EntityManager em;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void inheritedAuditFieldsTrackCreatorAndEditorAfterReload() {
        authenticate("creator");
        Category category = new Category();
        category.setName("Original category");
        em.persist(category);
        em.flush();
        String id = category.getId();
        em.clear();

        Category saved = em.find(Category.class, id);
        LocalDateTime createdAt = saved.getCreatedAt();
        assertThat(createdAt).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        assertThat(saved.getCreatedBy()).isEqualTo("creator");
        assertThat(saved.getUpdatedBy()).isEqualTo("creator");
        assertThat(saved.getDeleted()).isFalse();

        authenticate("editor");
        saved.setName("Updated category");
        saved.setDeleted(true);
        em.flush();
        em.clear();

        Category updated = em.find(Category.class, id);
        assertThat(updated.getName()).isEqualTo("Updated category");
        assertThat(updated.getCreatedAt()).isEqualTo(createdAt);
        assertThat(updated.getCreatedBy()).isEqualTo("creator");
        assertThat(updated.getUpdatedAt()).isAfterOrEqualTo(createdAt);
        assertThat(updated.getUpdatedBy()).isEqualTo("editor");
        assertThat(updated.getDeleted()).isTrue();
    }

    @Test
    void missingAuthenticationUsesSystemAuditor() {
        SecurityContextHolder.clearContext();
        assertSystemAuditor();
    }

    @Test
    void anonymousAuthenticationUsesSystemAuditor() {
        SecurityContextHolder.getContext().setAuthentication(
                new AnonymousAuthenticationToken("test-key", "anonymousUser",
                        List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));
        assertSystemAuditor();
    }

    private void assertSystemAuditor() {
        Category category = new Category();
        category.setName("System category");
        em.persist(category);
        em.flush();
        String id = category.getId();
        em.clear();

        Category saved = em.find(Category.class, id);
        assertThat(saved.getCreatedBy()).isEqualTo("system");
        assertThat(saved.getUpdatedBy()).isEqualTo("system");
    }

    private void authenticate(String username) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        username, null, List.of()));
    }
}
