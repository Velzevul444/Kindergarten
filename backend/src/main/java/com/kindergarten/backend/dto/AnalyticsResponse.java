package com.kindergarten.backend.dto;

import java.util.Map;

public record AnalyticsResponse(
        long total,
        long active,
        long archived,
        long withMedicalNote,
        double averagePriority,
        Map<String, Long> byGroup,
        Map<String, Long> byStatus,
        Map<Integer, Long> byPriorityBucket
) {}
