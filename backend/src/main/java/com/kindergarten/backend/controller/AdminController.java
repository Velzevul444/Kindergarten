package com.kindergarten.backend.controller;

import com.kindergarten.backend.domain.AuditEvent;
import com.kindergarten.backend.dto.AuditEventResponse;
import com.kindergarten.backend.dto.PasswordResetResponse;
import com.kindergarten.backend.dto.UserCreateRequest;
import com.kindergarten.backend.dto.UserCreatedResponse;
import com.kindergarten.backend.dto.UserDto;
import com.kindergarten.backend.dto.UserUpdateRequest;
import com.kindergarten.backend.service.AuditService;
import com.kindergarten.backend.service.UserAccountService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {
    private final UserAccountService userAccountService;
    private final AuditService auditService;

    public AdminController(UserAccountService userAccountService, AuditService auditService) {
        this.userAccountService = userAccountService;
        this.auditService = auditService;
    }

    @GetMapping("/users")
    public Page<UserDto> users(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("Номер страницы должен быть неотрицательным, размер — от 1 до 100");
        }
        if (!List.of("email", "name", "createdAt").contains(sortBy)) {
            throw new IllegalArgumentException("Сортировка по этому полю недоступна");
        }
        Sort sort = direction.equalsIgnoreCase("asc") ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
        return userAccountService.listUsers(PageRequest.of(page, size, sort));
    }

    @PostMapping("/users")
    public ResponseEntity<UserCreatedResponse> createUser(@Valid @RequestBody UserCreateRequest request) {
        return ResponseEntity.ok(userAccountService.createUser(request.email(), request.name(), request.roles()));
    }

    @PutMapping("/users/{id}")
    public ResponseEntity<UserDto> updateUser(@PathVariable UUID id, @Valid @RequestBody UserUpdateRequest request) {
        return ResponseEntity.ok(userAccountService.updateUser(id, request.email(), request.name(), request.roles(), request.enabled()));
    }

    @PostMapping("/users/{id}/reset-password")
    public ResponseEntity<PasswordResetResponse> resetPassword(@PathVariable UUID id) {
        return ResponseEntity.ok(new PasswordResetResponse(userAccountService.resetPassword(id)));
    }

    @GetMapping("/audit")
    public Page<AuditEventResponse> audit(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "occurredAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("Номер страницы должен быть неотрицательным, размер — от 1 до 100");
        }
        if (!List.of("occurredAt", "eventType", "entityType", "description").contains(sortBy)) {
            throw new IllegalArgumentException("Сортировка по этому полю недоступна");
        }
        Sort sort = direction.equalsIgnoreCase("asc") ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(page, size, sort);
        return auditService.search(q, pageable).map(this::toResponse);
    }

    private AuditEventResponse toResponse(AuditEvent event) {
        return new AuditEventResponse(
                event.getId(),
                event.getUser() == null ? null : event.getUser().getId(),
                event.getUser() == null ? null : event.getUser().getEmail(),
                event.getEventType(),
                event.getEntityType(),
                event.getEntityId(),
                event.getOccurredAt(),
                event.getDescription(),
                event.getCorrelationId()
        );
    }
}
