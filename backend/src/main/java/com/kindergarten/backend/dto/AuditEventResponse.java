package com.kindergarten.backend.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record AuditEventResponse(
        UUID id,
        UUID userId,
        String userEmail,
        String eventType,
        String entityType,
        String entityId,
        LocalDateTime occurredAt,
        String description,
        String correlationId
) {}
