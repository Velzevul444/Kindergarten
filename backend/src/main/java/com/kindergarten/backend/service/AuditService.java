package com.kindergarten.backend.service;

import com.kindergarten.backend.domain.AuditEvent;
import com.kindergarten.backend.domain.UserAccount;
import com.kindergarten.backend.repository.AuditEventRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.MDC;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class AuditService {
    private final AuditEventRepository auditEventRepository;

    public AuditService(AuditEventRepository auditEventRepository) {
        this.auditEventRepository = auditEventRepository;
    }

    @Transactional
    public void record(UserAccount user, String eventType, String entityType, String entityId, String description) {
        AuditEvent event = new AuditEvent();
        event.setUser(user);
        event.setEventType(eventType);
        event.setEntityType(entityType);
        event.setEntityId(entityId);
        event.setOccurredAt(LocalDateTime.now());
        event.setDescription(description);
        event.setCorrelationId(MDC.get("correlationId"));
        auditEventRepository.save(event);
    }

    @Transactional(readOnly = true)
    public Page<AuditEvent> findAll(Pageable pageable) {
        return auditEventRepository.findAllByOrderByOccurredAtDesc(pageable);
    }

    @Transactional(readOnly = true)
    public Page<AuditEvent> search(String query, Pageable pageable) {
        if (query == null || query.isBlank()) return findAll(pageable);
        return auditEventRepository.findByDescriptionContainingIgnoreCaseOrderByOccurredAtDesc(query.trim(), pageable);
    }
}
