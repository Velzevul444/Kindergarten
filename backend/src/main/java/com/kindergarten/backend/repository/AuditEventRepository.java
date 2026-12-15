package com.kindergarten.backend.repository;

import com.kindergarten.backend.domain.AuditEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
import java.util.List;

public interface AuditEventRepository extends JpaRepository<AuditEvent, UUID> {
    Page<AuditEvent> findAllByOrderByOccurredAtDesc(Pageable pageable);
    Page<AuditEvent> findByDescriptionContainingIgnoreCaseOrderByOccurredAtDesc(String query, Pageable pageable);
}
