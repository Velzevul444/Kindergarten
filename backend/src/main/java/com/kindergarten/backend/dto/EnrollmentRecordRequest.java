package com.kindergarten.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record EnrollmentRecordRequest(
        @NotBlank @Size(max = 100) String childName,
        @NotNull Integer parentId,
        @NotNull LocalDate createdAt,
        @NotBlank @Pattern(regexp = "New|Review|Approved|Rejected|Enrolled|Cancelled") String status
) {}
