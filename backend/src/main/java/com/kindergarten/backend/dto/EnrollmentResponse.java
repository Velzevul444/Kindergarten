package com.kindergarten.backend.dto;

import com.kindergarten.backend.domain.EnrollmentStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record EnrollmentResponse(
        UUID id,
        String externalCode,
        String childFullName,
        String parentFullName,
        String phone,
        String email,
        String address,
        UUID groupId,
        String groupName,
        EnrollmentStatus status,
        int priorityScore,
        boolean archived,
        boolean hasMedicalNote,
        String priorityLevel,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Long version,
        List<String> tags
) {}
