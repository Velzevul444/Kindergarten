package com.kindergarten.backend.dto;

import java.time.LocalDate;
import java.math.BigDecimal;

public record EnrollmentRecord(
        int id,
        String childName,
        int parentId,
        LocalDate createdAt,
        String status,
        String paymentStatus,
        BigDecimal paymentAmount) {}
