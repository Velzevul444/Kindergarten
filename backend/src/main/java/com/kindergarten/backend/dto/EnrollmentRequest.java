package com.kindergarten.backend.dto;

import com.kindergarten.backend.domain.EnrollmentStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Email;

import java.util.List;
import java.util.UUID;

public record EnrollmentRequest(
        @NotBlank @Size(max = 80) String externalCode,
        @NotBlank @Size(max = 200) String childFullName,
        @NotBlank @Size(max = 200) String parentFullName,
        @Size(max = 50) String phone,
        @Email @Size(max = 200) String email,
        @Size(max = 300) String address,
        @NotNull UUID groupId,
        EnrollmentStatus status,
        @Min(0) @Max(100) Integer priorityScore,
        boolean hasMedicalNote,
        List<@Size(max = 80) String> tags,
        Long version
) {
    public EnrollmentRequest {
        if (status == null) {
            status = EnrollmentStatus.NEW;
        }
        if (priorityScore == null) {
            priorityScore = 0;
        }
    }
}
