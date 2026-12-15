package com.kindergarten.backend.service;

import com.kindergarten.backend.domain.Role;
import com.kindergarten.backend.domain.UserAccount;
import com.kindergarten.backend.dto.UserDto;
import com.kindergarten.backend.dto.UserCreatedResponse;
import com.kindergarten.backend.repository.UserAccountRepository;
import com.kindergarten.backend.repository.RefreshSessionRepository;
import com.kindergarten.backend.domain.RefreshSession;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.Authentication;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.security.SecureRandom;
import java.util.Base64;
import com.kindergarten.backend.error.ResourceNotFoundException;

@Service
public class UserAccountService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshSessionRepository refreshSessionRepository;
    private final AuditService auditService;

    public UserAccountService(
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder,
            RefreshSessionRepository refreshSessionRepository,
            AuditService auditService) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.refreshSessionRepository = refreshSessionRepository;
        this.auditService = auditService;
    }

    public UserDto getUserDto(UserAccount user) {
        return new UserDto(
                user.getId(),
                user.getEmail(),
                user.getName(),
                user.isEnabled(),
                user.isPasswordChangeRequired(),
                user.getRoles()
        );
    }

    public Page<UserDto> listUsers(Pageable pageable) {
        return userAccountRepository.findAll(pageable).map(this::getUserDto);
    }

    @Transactional
    public UserCreatedResponse createUser(String email, String name, Set<Role> roles) {
        String normalizedEmail = email.trim().toLowerCase(java.util.Locale.ROOT);
        if (userAccountRepository.findByEmailIgnoreCase(normalizedEmail).isPresent()) {
            throw new IllegalArgumentException("User already exists");
        }
        String rawPassword = temporaryPassword();
        UserAccount user = new UserAccount();
        user.setEmail(normalizedEmail);
        user.setName(name.trim());
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setEnabled(true);
        user.setPasswordChangeRequired(true);
        user.setRoles(roles == null || roles.isEmpty() ? Set.of(Role.VIEWER) : new HashSet<>(roles));
        UserAccount saved = userAccountRepository.save(user);
        audit(saved, "USER_CREATED", "Создан пользователь " + saved.getEmail());
        return new UserCreatedResponse(getUserDto(saved), rawPassword);
    }

    @Transactional
    public UserDto updateUser(UUID userId, String email, String name, Set<Role> roles, Boolean enabled) {
        UserAccount user = userAccountRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Пользователь не найден"));
        if (email != null && !email.isBlank()) {
            String normalizedEmail = email.trim().toLowerCase(java.util.Locale.ROOT);
            userAccountRepository.findByEmailIgnoreCase(normalizedEmail)
                    .filter(existing -> !existing.getId().equals(userId))
                    .ifPresent(existing -> { throw new IllegalArgumentException("Логин уже используется"); });
            user.setEmail(normalizedEmail);
        }
        if (name != null && !name.isBlank()) {
            user.setName(name.trim());
        }
        if (roles != null) {
            if (roles.isEmpty()) throw new IllegalArgumentException("У пользователя должна быть хотя бы одна роль");
            user.setRoles(new HashSet<>(roles));
        }
        if (enabled != null) {
            user.setEnabled(enabled);
            if (!enabled) revokeSessions(user);
        }
        UserAccount saved = userAccountRepository.save(user);
        audit(saved, "USER_UPDATED", "Изменены данные пользователя " + saved.getEmail());
        return getUserDto(saved);
    }

    @Transactional
    public String resetPassword(UUID userId) {
        UserAccount user = userAccountRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Пользователь не найден"));
        String rawPassword = temporaryPassword();
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setPasswordChangeRequired(true);
        userAccountRepository.save(user);
        revokeSessions(user);
        audit(user, "PASSWORD_RESET", "Сброшен пароль пользователя " + user.getEmail());
        return rawPassword;
    }

    private void revokeSessions(UserAccount user) {
        for (RefreshSession session : refreshSessionRepository.findByUserAccountAndRevokedAtIsNull(user)) {
            session.setRevokedAt(java.time.LocalDateTime.now());
        }
    }

    private void audit(UserAccount subject, String eventType, String description) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserAccount actor = authentication == null || !authentication.isAuthenticated()
                ? null
                : userAccountRepository.findByEmailIgnoreCase(authentication.getName()).orElse(null);
        auditService.record(actor, eventType, "UserAccount", subject.getId().toString(), description);
    }

    private String temporaryPassword() {
        byte[] random = new byte[24];
        RANDOM.nextBytes(random);
        return "Aa1!" + Base64.getUrlEncoder().withoutPadding().encodeToString(random);
    }
}
