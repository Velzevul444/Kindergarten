package com.kindergarten.backend.dto;

import com.kindergarten.backend.domain.EnrollmentStatus;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;
import java.util.UUID;

public record BulkRequest(
        @NotEmpty List<UUID> ids,
        String action,
        EnrollmentStatus status,
        String tag
) {}
