package com.kindergarten.backend.controller;

import com.kindergarten.backend.domain.UserAccount;
import com.kindergarten.backend.dto.AuthResponse;
import com.kindergarten.backend.dto.LoginRequest;
import com.kindergarten.backend.dto.PasswordChangeRequest;
import com.kindergarten.backend.dto.RegistrationCodeRequest;
import com.kindergarten.backend.dto.RegistrationRequest;
import com.kindergarten.backend.dto.RefreshRequest;
import com.kindergarten.backend.dto.UserDto;
import com.kindergarten.backend.error.ResourceNotFoundException;
import com.kindergarten.backend.repository.UserAccountRepository;
import com.kindergarten.backend.service.AuthService;
import com.kindergarten.backend.service.UserAccountService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    private final UserAccountRepository userAccountRepository;
    private final UserAccountService userAccountService;

    public AuthController(AuthService authService, UserAccountRepository userAccountRepository, UserAccountService userAccountService) {
        this.authService = authService;
        this.userAccountRepository = userAccountRepository;
        this.userAccountService = userAccountService;
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request.email(), request.password()));
    }

    @PostMapping("/registration-code")
    public ResponseEntity<Void> requestRegistrationCode(@Valid @RequestBody RegistrationCodeRequest request) {
        authService.requestRegistrationCode(request.email());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegistrationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                authService.register(request.email(), request.name(), request.password(), request.code()));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return ResponseEntity.ok(authService.refresh(request.refreshToken()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshRequest request) {
        authService.logout(request.refreshToken());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public ResponseEntity<UserDto> me() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        UserAccount account = userAccountRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("Пользователь не найден"));
        return ResponseEntity.ok(userAccountService.getUserDto(account));
    }

    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody PasswordChangeRequest request) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        UserAccount account = userAccountRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("Пользователь не найден"));
        authService.changePassword(email, request.currentPassword(), request.newPassword());
        return ResponseEntity.noContent().build();
    }
}
