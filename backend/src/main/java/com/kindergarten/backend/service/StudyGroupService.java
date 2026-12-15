package com.kindergarten.backend.service;

import com.kindergarten.backend.domain.StudyGroup;
import com.kindergarten.backend.dto.GroupRequest;
import com.kindergarten.backend.dto.GroupResponse;
import com.kindergarten.backend.repository.StudyGroupRepository;
import com.kindergarten.backend.repository.UserAccountRepository;
import com.kindergarten.backend.domain.UserAccount;
import com.kindergarten.backend.service.AuditService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.kindergarten.backend.error.ResourceNotFoundException;

import java.util.List;
import java.util.UUID;

@Service
public class StudyGroupService {
    private final StudyGroupRepository studyGroupRepository;
    private final UserAccountRepository userAccountRepository;
    private final AuditService auditService;

    public StudyGroupService(StudyGroupRepository studyGroupRepository, UserAccountRepository userAccountRepository, AuditService auditService) {
        this.studyGroupRepository = studyGroupRepository;
        this.userAccountRepository = userAccountRepository;
        this.auditService = auditService;
    }

    public List<GroupResponse> findAll() {
        return studyGroupRepository.findAll().stream()
                .map(group -> new GroupResponse(group.getId(), group.getName(), group.isActive(), group.getCreatedAt()))
                .toList();
    }

    @Transactional
    public GroupResponse create(GroupRequest request) {
        String name = request.name().trim();
        if (name.isBlank()) throw new IllegalArgumentException("Group name is required");
        StudyGroup group = new StudyGroup(name);
        StudyGroup saved = studyGroupRepository.save(group);
        audit(saved, "REFERENCE_CREATED", "Создана группа " + saved.getName());
        return toResponse(saved);
    }

    @Transactional
    public GroupResponse update(UUID id, String name) {
        StudyGroup group = studyGroupRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Группа не найдена"));
        if (name != null && !name.isBlank()) group.setName(name.trim());
        StudyGroup saved = studyGroupRepository.save(group);
        audit(saved, "REFERENCE_UPDATED", "Изменена группа " + saved.getName());
        return toResponse(saved);
    }

    @Transactional
    public GroupResponse toggle(UUID id) {
        StudyGroup group = studyGroupRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Группа не найдена"));
        group.setActive(!group.isActive());
        StudyGroup saved = studyGroupRepository.save(group);
        audit(saved, "REFERENCE_TOGGLED", saved.isActive() ? "Группа включена" : "Группа отключена");
        return toResponse(saved);
    }

    private void audit(StudyGroup group, String eventType, String description) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserAccount actor = authentication == null || !authentication.isAuthenticated()
                ? null
                : userAccountRepository.findByEmailIgnoreCase(authentication.getName()).orElse(null);
        auditService.record(actor, eventType, "StudyGroup", group.getId().toString(), description);
    }

    private GroupResponse toResponse(StudyGroup group) {
        return new GroupResponse(group.getId(), group.getName(), group.isActive(), group.getCreatedAt());
    }
}
