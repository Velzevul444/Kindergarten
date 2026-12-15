package com.kindergarten.backend.service;

import com.kindergarten.backend.domain.Enrollment;
import com.kindergarten.backend.domain.EnrollmentStatus;
import com.kindergarten.backend.dto.AnalyticsResponse;
import com.kindergarten.backend.repository.EnrollmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AnalyticsService {
    private final EnrollmentRepository enrollmentRepository;

    public AnalyticsService(EnrollmentRepository enrollmentRepository) {
        this.enrollmentRepository = enrollmentRepository;
    }

    @Transactional(readOnly = true)
    public AnalyticsResponse getSummary() {
        List<Enrollment> all = enrollmentRepository.findAll();
        long total = all.size();
        long active = all.stream().filter(item -> !item.isArchived()).count();
        long archived = all.stream().filter(Enrollment::isArchived).count();
        long withMedicalNote = all.stream().filter(Enrollment::isHasMedicalNote).count();
        double averagePriority = all.stream().mapToInt(Enrollment::getPriorityScore).average().orElse(0.0);

        Map<String, Long> byGroup = new LinkedHashMap<>();
        all.stream().filter(item -> item.getGroup() != null)
                .collect(java.util.stream.Collectors.groupingBy(item -> item.getGroup().getName(), java.util.stream.Collectors.counting()))
                .forEach(byGroup::put);

        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (EnrollmentStatus status : EnrollmentStatus.values()) {
            byStatus.put(status.name(), all.stream().filter(item -> item.getStatus() == status).count());
        }

        Map<Integer, Long> byPriorityBucket = new LinkedHashMap<>();
        byPriorityBucket.put(0, all.stream().filter(item -> item.getPriorityScore() <= 33).count());
        byPriorityBucket.put(1, all.stream().filter(item -> item.getPriorityScore() >= 34 && item.getPriorityScore() <= 66).count());
        byPriorityBucket.put(2, all.stream().filter(item -> item.getPriorityScore() >= 67).count());

        return new AnalyticsResponse(total, active, archived, withMedicalNote, averagePriority, byGroup, byStatus, byPriorityBucket);
    }
}
