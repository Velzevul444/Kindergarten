package com.kindergarten.backend.service;

import com.kindergarten.backend.domain.RefreshSession;
import com.kindergarten.backend.domain.Role;
import com.kindergarten.backend.domain.UserAccount;
import com.kindergarten.backend.dto.AuthResponse;
import com.kindergarten.backend.repository.RefreshSessionRepository;
import com.kindergarten.backend.repository.UserAccountRepository;
import com.kindergarten.backend.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Optional;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.time.Duration;

@Service
public class AuthService {
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private final UserAccountRepository userAccountRepository;
    private final RefreshSessionRepository refreshSessionRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final EmailVerificationService emailVerificationService;

    public AuthService(
            UserAccountRepository userAccountRepository,
            RefreshSessionRepository refreshSessionRepository,
            JwtService jwtService,
            PasswordEncoder passwordEncoder,
            AuditService auditService,
            EmailVerificationService emailVerificationService) {
        this.userAccountRepository = userAccountRepository;
        this.refreshSessionRepository = refreshSessionRepository;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.emailVerificationService = emailVerificationService;
    }

    public void requestRegistrationCode(String email) {
        String normalizedEmail = normalizeEmail(email);
        if (userAccountRepository.findByEmailIgnoreCase(normalizedEmail).isPresent()) {
            throw new IllegalArgumentException("Пользователь с такой почтой уже зарегистрирован.");
        }
        emailVerificationService.requestCode(normalizedEmail);
    }

    @Transactional
    public AuthResponse register(String email, String name, String password, String code) {
        String normalizedEmail = normalizeEmail(email);
        if (userAccountRepository.findByEmailIgnoreCase(normalizedEmail).isPresent()) {
            throw new IllegalArgumentException("Пользователь с такой почтой уже зарегистрирован.");
        }
        if (name == null || name.isBlank() || name.trim().length() > 150) {
            throw new IllegalArgumentException("Укажите имя длиной не более 150 символов.");
        }
        if (!isValidPassword(password)) {
            throw new IllegalArgumentException(
                    "Пароль должен содержать не менее 10 символов, заглавную и строчную букву и цифру.");
        }

        emailVerificationService.verifyCode(normalizedEmail, code);

        UserAccount user = new UserAccount();
        user.setEmail(normalizedEmail);
        user.setName(name.trim());
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setEnabled(true);
        user.setPasswordChangeRequired(false);
        user.setRoles(new HashSet<>(Set.of(Role.EDITOR)));
        UserAccount saved = userAccountRepository.save(user);
        auditService.record(saved, "USER_REGISTERED", "UserAccount", saved.getId().toString(),
                "Регистрация нового пользователя");
        return login(normalizedEmail, password);
    }

    public AuthResponse login(String email, String password) {
        UserAccount user = userAccountRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new InvalidCredentialsException());
        if (!user.isEnabled()) {
            throw new InvalidCredentialsException();
        }
        LocalDateTime now = LocalDateTime.now();
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            throw new AccountLockedException();
        }
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            int failedAttempts = user.getFailedLoginAttempts() + 1;
            user.setFailedLoginAttempts(failedAttempts);
            if (failedAttempts >= MAX_FAILED_ATTEMPTS) {
                user.setFailedLoginAttempts(0);
                user.setLockedUntil(now.plus(LOCK_DURATION));
            }
            userAccountRepository.save(user);
            auditService.record(user, "LOGIN_FAILED", "UserAccount", user.getId().toString(), "Неудачная попытка входа");
            throw new InvalidCredentialsException();
        }

        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        userAccountRepository.save(user);
        String role = highestRole(user);
        String accessToken = jwtService.generateAccessToken(user.getId(), user.getEmail(), role);
        String refreshToken = jwtService.generateRefreshToken(user.getId());

        RefreshSession session = new RefreshSession();
        session.setUserAccount(user);
        session.setTokenHash(hashToken(refreshToken));
        session.setExpiresAt(LocalDateTime.now().plusDays(jwtService.getRefreshDays()));
        refreshSessionRepository.save(session);
        auditService.record(user, "LOGIN", "UserAccount", user.getId().toString(), "Вход в систему");

        return new AuthResponse(user.getId(), user.getEmail(), user.getName(), accessToken, refreshToken, role, user.isPasswordChangeRequired());
    }

    @Transactional
    public AuthResponse refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new InvalidCredentialsException();
        }
        String tokenHash = hashToken(refreshToken);
        RefreshSession session = refreshSessionRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new IllegalArgumentException("Invalid refresh token"));
        if (session.getRevokedAt() != null || session.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Refresh token expired");
        }
        UserAccount user = session.getUserAccount();
        if (!user.isEnabled()) {
            throw new IllegalArgumentException("Account disabled");
        }

        String role = highestRole(user);
        String newAccess = jwtService.generateAccessToken(user.getId(), user.getEmail(), role);
        String newRefresh = jwtService.generateRefreshToken(user.getId());
        session.setTokenHash(hashToken(newRefresh));
        session.setExpiresAt(LocalDateTime.now().plusDays(jwtService.getRefreshDays()));
        refreshSessionRepository.save(session);

        return new AuthResponse(user.getId(), user.getEmail(), user.getName(), newAccess, newRefresh, role, user.isPasswordChangeRequired());
    }

    @Transactional
    public void logout(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            return;
        }
        Optional<RefreshSession> session = refreshSessionRepository.findByTokenHash(hashToken(refreshToken));
        session.ifPresent(existing -> {
            existing.setRevokedAt(LocalDateTime.now());
            refreshSessionRepository.save(existing);
            auditService.record(existing.getUserAccount(), "LOGOUT", "UserAccount",
                    existing.getUserAccount().getId().toString(), "Выход из системы");
        });
    }

    @Transactional
    public void changePassword(String email, String currentPassword, String newPassword) {
        UserAccount user = userAccountRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new IllegalArgumentException("Пользователь не найден"));
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }
        if (newPassword == null || newPassword.length() < 10
                || newPassword.chars().noneMatch(Character::isUpperCase)
                || newPassword.chars().noneMatch(Character::isLowerCase)
                || newPassword.chars().noneMatch(Character::isDigit)) {
            throw new IllegalArgumentException("Пароль должен содержать не менее 10 символов, заглавную и строчную букву и цифру");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setPasswordChangeRequired(false);
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        userAccountRepository.save(user);
        for (RefreshSession session : refreshSessionRepository.findByUserAccountAndRevokedAtIsNull(user)) {
            session.setRevokedAt(LocalDateTime.now());
        }
        auditService.record(user, "PASSWORD_CHANGED", "UserAccount", user.getId().toString(), "Пароль изменен");
    }

    public static class InvalidCredentialsException extends RuntimeException {
        public InvalidCredentialsException() {
            super("Неверный логин или пароль");
        }
    }

    public static class AccountLockedException extends RuntimeException {
        public AccountLockedException() {
            super("Учетная запись временно заблокирована после нескольких неудачных попыток входа");
        }
    }

    private String highestRole(UserAccount user) {
        if (user.getRoles().contains(Role.ADMIN)) return Role.ADMIN.name();
        if (user.getRoles().contains(Role.EDITOR)) return Role.EDITOR.name();
        return Role.VIEWER.name();
    }

    private boolean isValidPassword(String password) {
        return password != null && password.length() >= 10 && password.length() <= 72
                && password.chars().anyMatch(Character::isUpperCase)
                && password.chars().anyMatch(Character::isLowerCase)
                && password.chars().anyMatch(Character::isDigit);
    }

    private String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Укажите адрес электронной почты.");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String hashToken(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Hashing failed", e);
        }
    }
}
