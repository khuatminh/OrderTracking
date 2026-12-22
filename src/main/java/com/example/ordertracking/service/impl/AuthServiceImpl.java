package com.example.ordertracking.service.impl;

import com.example.ordertracking.dto.auth.AccountResponse;
import com.example.ordertracking.dto.auth.ForgotPasswordRequest;
import com.example.ordertracking.dto.auth.LoginRequest;
import com.example.ordertracking.dto.auth.LoginResponse;
import com.example.ordertracking.dto.auth.RegisterRequest;
import com.example.ordertracking.dto.auth.ResetPasswordRequest;
import com.example.ordertracking.entity.PasswordResetToken;
import com.example.ordertracking.entity.Role;
import com.example.ordertracking.entity.User;
import com.example.ordertracking.entity.UserRole;
import com.example.ordertracking.exception.ApplicationErrors;
import com.example.ordertracking.repository.PasswordResetTokenRepository;
import com.example.ordertracking.repository.RoleRepository;
import com.example.ordertracking.repository.UserRepository;
import com.example.ordertracking.repository.UserRoleRepository;
import com.example.ordertracking.service.AuthService;
import com.example.ordertracking.service.PasswordResetNotifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

@Service
@Transactional
public class AuthServiceImpl implements AuthService {
    private static final String CUSTOMER_ROLE = "USER";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordResetTokenRepository resetTokenRepository;
    private final UserDetailsService userDetailsService;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetNotifier notifier;
    private final long resetMinutes;
    private final String dummyHash;

    public AuthServiceImpl(UserRepository userRepository, RoleRepository roleRepository,
            UserRoleRepository userRoleRepository, PasswordResetTokenRepository resetTokenRepository,
            UserDetailsService userDetailsService, PasswordEncoder passwordEncoder,
            PasswordResetNotifier notifier,
            @Value("${app.password-reset.expiration-minutes:15}") long resetMinutes) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.resetTokenRepository = resetTokenRepository;
        this.userDetailsService = userDetailsService;
        this.passwordEncoder = passwordEncoder;
        this.notifier = notifier;
        this.resetMinutes = resetMinutes;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    @Override
    public AccountResponse register(RegisterRequest request) {
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        String phone = request.getPhone().trim();
        if (userRepository.existsByUsernameIgnoreCase(email)
                || userRepository.existsByEmailIgnoreCaseAndDeletedFalse(email)
                || userRepository.existsByPhoneAndDeletedFalse(phone)) {
            throw ApplicationErrors.ACCOUNT_EXISTS;
        }
        Role role = roleRepository.findFirstByNameAndDeletedFalse(CUSTOMER_ROLE).orElseGet(() -> {
            Role created = new Role();
            created.setName(CUSTOMER_ROLE);
            return roleRepository.save(created);
        });

        User user = new User();
        user.setUsername(email);
        user.setEmail(email);
        user.setPhone(phone);
        user.setName(request.getName().trim());
        user.setDob(request.getDob());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw ApplicationErrors.ACCOUNT_EXISTS;
        }
        UserRole userRole = new UserRole();
        userRole.setUser(user);
        userRole.setRole(role);
        userRoleRepository.save(userRole);
        user.getUserRoles().add(userRole);

        return new AccountResponse(user.getId(), user.getUsername(), user.getName(), user.getEmail(),
                user.getPhone(), user.getDob(), List.of(CUSTOMER_ROLE));
    }

    @Override
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        List<User> candidates = userRepository.findLoginCandidates(request.getLogin().trim());
        User user = candidates.size() == 1 ? candidates.get(0) : null;
        String hash = user == null || user.getPasswordHash() == null ? dummyHash : user.getPasswordHash();
        boolean passwordOk = passwordEncoder.matches(request.getPassword(), hash);
        if (user == null || user.getPasswordHash() == null || !passwordOk) {
            throw ApplicationErrors.LOGIN_FAILED;
        }

        UserDetails details;
        try {
            details = userDetailsService.loadUserByUsername(user.getUsername());
        } catch (UsernameNotFoundException e) {
            throw ApplicationErrors.LOGIN_FAILED;
        }
        List<String> roles = new ArrayList<>();
        for (GrantedAuthority authority : details.getAuthorities()) {
            roles.add(authority.getAuthority().replaceFirst("^ROLE_", ""));
        }
        if (request.getRole() != null && !roles.contains(request.getRole().name())) {
            throw ApplicationErrors.LOGIN_ROLE_MISMATCH;
        }
        return new LoginResponse(user.getUsername(), user.getName(), roles);
    }

    @Override
    public void forgotPassword(ForgotPasswordRequest request) {
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findFirstByEmailIgnoreCaseAndDeletedFalseOrderByCreatedAtAsc(email).orElse(null);
        if (user == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        invalidateTokens(user, now);
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setTokenHash(sha256(rawToken));
        token.setExpiresAt(now.plusMinutes(resetMinutes));
        resetTokenRepository.save(token);
        notifier.send(user, rawToken, token.getExpiresAt());
    }

    @Override
    public void resetPassword(ResetPasswordRequest request) {
        PasswordResetToken token = resetTokenRepository.findForUpdate(sha256(request.getToken().trim()))
                .orElseThrow(() -> ApplicationErrors.RESET_TOKEN_INVALID);
        LocalDateTime now = LocalDateTime.now();
        User user = token.getUser();
        if (token.getUsedAt() != null || !token.getExpiresAt().isAfter(now) || Boolean.TRUE.equals(user.getDeleted())) {
            throw ApplicationErrors.RESET_TOKEN_INVALID;
        }
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        invalidateTokens(user, now);
    }

    private void invalidateTokens(User user, LocalDateTime now) {
        for (PasswordResetToken token : resetTokenRepository.findByUserIdAndUsedAtIsNullAndDeletedFalse(user.getId())) {
            token.setUsedAt(now);
        }
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
