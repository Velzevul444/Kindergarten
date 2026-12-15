package com.kindergarten.backend.service;

import com.kindergarten.backend.domain.Enrollment;
import com.kindergarten.backend.domain.EnrollmentNote;
import com.kindergarten.backend.domain.EnrollmentStatus;
import com.kindergarten.backend.domain.EnrollmentTag;
import com.kindergarten.backend.domain.StudyGroup;
import com.kindergarten.backend.domain.UserAccount;
import com.kindergarten.backend.dto.EnrollmentRequest;
import com.kindergarten.backend.dto.EnrollmentResponse;
import com.kindergarten.backend.dto.NoteRequest;
import com.kindergarten.backend.dto.NoteResponse;
import com.kindergarten.backend.dto.NoteUpdateRequest;
import com.kindergarten.backend.dto.BulkResult;
import com.kindergarten.backend.error.ResourceNotFoundException;
import com.kindergarten.backend.service.AuditService;
import com.kindergarten.backend.repository.EnrollmentNoteRepository;
import com.kindergarten.backend.repository.EnrollmentRepository;
import com.kindergarten.backend.repository.EnrollmentTagRepository;
import com.kindergarten.backend.repository.StudyGroupRepository;
import com.kindergarten.backend.repository.UserAccountRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.Authentication;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class EnrollmentService {
    private final EnrollmentRepository enrollmentRepository;
    private final StudyGroupRepository studyGroupRepository;
    private final EnrollmentTagRepository enrollmentTagRepository;
    private final EnrollmentNoteRepository enrollmentNoteRepository;
    private final UserAccountRepository userAccountRepository;
    private final AuditService auditService;

    public EnrollmentService(
            EnrollmentRepository enrollmentRepository,
            StudyGroupRepository studyGroupRepository,
            EnrollmentTagRepository enrollmentTagRepository,
            EnrollmentNoteRepository enrollmentNoteRepository,
            UserAccountRepository userAccountRepository,
            AuditService auditService) {
        this.enrollmentRepository = enrollmentRepository;
        this.studyGroupRepository = studyGroupRepository;
        this.enrollmentTagRepository = enrollmentTagRepository;
        this.enrollmentNoteRepository = enrollmentNoteRepository;
        this.userAccountRepository = userAccountRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public Page<EnrollmentResponse> findAll(
            String q,
            UUID groupId,
            EnrollmentStatus status,
            Boolean archived,
            Boolean hasMedicalNote,
            Integer minPriority,
            Integer maxPriority,
            String priorityLevel,
            String tag,
            Pageable pageable) {
        Specification<Enrollment> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                String pattern = "%" + q.toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("childFullName")), pattern),
                        cb.like(cb.lower(root.get("parentFullName")), pattern),
                        cb.like(cb.lower(root.get("externalCode")), pattern)
                ));
            }
            if (groupId != null) {
                predicates.add(cb.equal(root.get("group").get("id"), groupId));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (archived != null) {
                predicates.add(cb.equal(root.get("archived"), archived));
            }
            if (hasMedicalNote != null) {
                predicates.add(cb.equal(root.get("hasMedicalNote"), hasMedicalNote));
            }
            if (minPriority != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("priorityScore"), minPriority));
            }
            if (maxPriority != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("priorityScore"), maxPriority));
            }
            if (priorityLevel != null && !priorityLevel.isBlank()) {
                int[] range = priorityRange(priorityLevel);
                predicates.add(cb.between(root.get("priorityScore"), range[0], range[1]));
            }
            if (tag != null && !tag.isBlank()) {
                var tagQuery = query.subquery(UUID.class);
                var tagRoot = tagQuery.from(EnrollmentTag.class);
                tagQuery.select(tagRoot.get("enrollment").get("id"))
                        .where(cb.equal(tagRoot.get("enrollment").get("id"), root.get("id")),
                                cb.equal(cb.lower(tagRoot.get("name")), tag.trim().toLowerCase(Locale.ROOT)));
                predicates.add(cb.exists(tagQuery));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        return enrollmentRepository.findAll(spec, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public EnrollmentResponse getById(UUID id) {
        return toResponse(enrollmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Заявление не найдено")));
    }

    @Transactional(readOnly = true)
    public StudyGroup getDefaultGroup() {
        return studyGroupRepository.findByNameIgnoreCase("Не распределена")
                .orElseThrow(() -> new ResourceNotFoundException("Не найдена стандартная группа для импорта"));
    }

    @Transactional
    public EnrollmentResponse create(EnrollmentRequest request) {
        validateEditableStatus(request.status());
        if (enrollmentRepository.existsByExternalCodeIgnoreCase(request.externalCode().trim())) {
            throw new IllegalArgumentException("Enrollment code already exists");
        }
        Enrollment enrollment = new Enrollment();
        enrollment.setExternalCode(request.externalCode().trim());
        enrollment.setChildFullName(request.childFullName().trim());
        enrollment.setParentFullName(request.parentFullName().trim());
        enrollment.setPhone(request.phone());
        enrollment.setEmail(request.email());
        enrollment.setAddress(request.address());
        enrollment.setStatus(request.status());
        enrollment.setPriorityScore(request.priorityScore());
        enrollment.setHasMedicalNote(request.hasMedicalNote());
        enrollment.setArchived(false);
        StudyGroup group = studyGroupRepository.findById(request.groupId())
                .orElseThrow(() -> new ResourceNotFoundException("Группа не найдена"));
        if (!group.isActive()) throw new IllegalArgumentException("Нельзя назначить отключенную группу");
        enrollment.setGroup(group);
        Enrollment saved = enrollmentRepository.saveAndFlush(enrollment);
        setTags(saved, request.tags());
        audit("ENROLLMENT_CREATED", saved, "Создано заявление " + saved.getExternalCode());
        return toResponse(saved);
    }

    @Transactional
    public EnrollmentResponse update(UUID id, EnrollmentRequest request) {
        validateEditableStatus(request.status());
        Enrollment enrollment = enrollmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Заявление не найдено"));
        if (request.version() == null || !request.version().equals(enrollment.getVersion())) {
            throw new org.springframework.orm.ObjectOptimisticLockingFailureException(Enrollment.class, id);
        }
        if (enrollmentRepository.existsByExternalCodeIgnoreCaseAndIdNot(request.externalCode().trim(), id)) {
            throw new IllegalArgumentException("Код заявления уже используется");
        }
        enrollment.setExternalCode(request.externalCode().trim());
        enrollment.setChildFullName(request.childFullName().trim());
        enrollment.setParentFullName(request.parentFullName().trim());
        enrollment.setPhone(request.phone());
        enrollment.setEmail(request.email());
        enrollment.setAddress(request.address());
        enrollment.setStatus(request.status());
        enrollment.setPriorityScore(request.priorityScore());
        enrollment.setHasMedicalNote(request.hasMedicalNote());
        enrollment.setUpdatedAt(java.time.LocalDateTime.now());
        StudyGroup group = studyGroupRepository.findById(request.groupId())
                .orElseThrow(() -> new ResourceNotFoundException("Группа не найдена"));
        if (!group.isActive() && !group.getId().equals(enrollment.getGroup().getId())) {
            throw new IllegalArgumentException("Нельзя назначить отключенную группу");
        }
        enrollment.setGroup(group);
        Enrollment saved = enrollmentRepository.saveAndFlush(enrollment);
        setTags(saved, request.tags());
        audit("ENROLLMENT_UPDATED", saved, "Изменено заявление " + saved.getExternalCode());
        return toResponse(saved);
    }

    @Transactional
    public void archive(UUID id) {
        Enrollment enrollment = enrollmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Заявление не найдено"));
        enrollment.setArchived(true);
        enrollment.setStatus(EnrollmentStatus.ARCHIVED);
        enrollmentRepository.save(enrollment);
        audit("ENROLLMENT_ARCHIVED", enrollment, "Заявление перемещено в архив");
    }

    @Transactional
    public void restore(UUID id) {
        Enrollment enrollment = enrollmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Заявление не найдено"));
        enrollment.setArchived(false);
        if (enrollment.getStatus() == EnrollmentStatus.ARCHIVED) {
            enrollment.setStatus(EnrollmentStatus.NEW);
        }
        enrollmentRepository.save(enrollment);
        audit("ENROLLMENT_RESTORED", enrollment, "Заявление восстановлено из архива");
    }

    @Transactional
    public void delete(UUID id) {
        Enrollment enrollment = enrollmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Заявление не найдено"));
        audit("ENROLLMENT_DELETED", enrollment, "Заявление окончательно удалено");
        enrollmentRepository.delete(enrollment);
    }

    @Transactional
    public BulkResult bulk(List<UUID> ids, String action, EnrollmentStatus status, String tag) {
        List<UUID> succeeded = new ArrayList<>();
        List<BulkResult.BulkFailure> failed = new ArrayList<>();
        if (ids.size() > 500) {
            throw new IllegalArgumentException("За одну операцию можно обработать не более 500 заявлений");
        }
        for (UUID id : ids.stream().distinct().toList()) {
            try {
                switch (action.toLowerCase(Locale.ROOT)) {
                    case "archive" -> archive(id);
                    case "restore" -> restore(id);
                    case "status" -> updateStatus(id, status);
                    case "add-tag" -> addTag(id, tag);
                    case "remove-tag" -> removeTag(id, tag);
                    default -> throw new IllegalArgumentException("Неизвестная массовая операция");
                }
                succeeded.add(id);
            } catch (RuntimeException error) {
                failed.add(new BulkResult.BulkFailure(id, error.getMessage()));
            }
        }
        return new BulkResult(succeeded, failed);
    }

    private void updateStatus(UUID id, EnrollmentStatus status) {
        if (status == null || status == EnrollmentStatus.ARCHIVED) {
            throw new IllegalArgumentException("Укажите допустимый статус");
        }
        Enrollment enrollment = enrollmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Заявление не найдено"));
        enrollment.setStatus(status);
        enrollment.setUpdatedAt(java.time.LocalDateTime.now());
        enrollmentRepository.save(enrollment);
        audit("ENROLLMENT_STATUS_CHANGED", enrollment, "Изменен статус на " + status);
    }

    @Transactional
    public void addTag(UUID id, String tag) {
        Enrollment enrollment = enrollmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Заявление не найдено"));
        if (tag == null || tag.isBlank()) throw new IllegalArgumentException("Tag is required");
        if (enrollment.getTags().stream().noneMatch(item -> item.getName().equalsIgnoreCase(tag.trim()))) {
            enrollmentTagRepository.save(new EnrollmentTag(enrollment, tag.trim()));
        }
    }

    @Transactional
    public void removeTag(UUID id, String tag) {
        Enrollment enrollment = enrollmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Заявление не найдено"));
        enrollmentTagRepository.deleteByEnrollmentAndName(enrollment, tag.trim());
    }

    @Transactional(readOnly = true)
    public List<NoteResponse> getNotes(UUID enrollmentId) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Заявление не найдено"));
        return enrollmentNoteRepository.findByEnrollmentOrderByCreatedAtDesc(enrollment).stream()
                .map(note -> new NoteResponse(
                        note.getId(),
                        note.getAuthor().getId(),
                        note.getAuthor().getName(),
                        note.getMessage(),
                        note.isPinned(),
                        note.getCreatedAt(),
                        note.getUpdatedAt()))
                .toList();
    }

    @Transactional
    public NoteResponse addNote(UUID enrollmentId, String authorEmail, NoteRequest request) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Заявление не найдено"));
        UserAccount author = userAccountRepository.findByEmailIgnoreCase(authorEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Пользователь не найден"));
        EnrollmentNote note = new EnrollmentNote();
        note.setEnrollment(enrollment);
        note.setAuthor(author);
        note.setMessage(request.message());
        note.setPinned(request.pinned());
        EnrollmentNote saved = enrollmentNoteRepository.save(note);
        audit("NOTE_CREATED", enrollment, "Добавлена заметка к заявлению");
        return new NoteResponse(saved.getId(), author.getId(), author.getName(), saved.getMessage(), saved.isPinned(), saved.getCreatedAt(), saved.getUpdatedAt());
    }

    @Transactional
    public NoteResponse updateNote(UUID enrollmentId, UUID noteId, String actorEmail, NoteUpdateRequest request) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Заявление не найдено"));
        EnrollmentNote note = enrollmentNoteRepository.findByIdAndEnrollment(noteId, enrollment)
                .orElseThrow(() -> new ResourceNotFoundException("Заметка не найдена"));
        UserAccount actor = userAccountRepository.findByEmailIgnoreCase(actorEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Пользователь не найден"));
        if (!note.getAuthor().getId().equals(actor.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("Изменить заметку может только автор или администратор");
        }
        note.setMessage(request.message().trim());
        note.setPinned(request.pinned());
        note.setUpdatedAt(java.time.LocalDateTime.now());
        return noteResponse(enrollmentNoteRepository.save(note));
    }

    @Transactional
    public void deleteNote(UUID enrollmentId, UUID noteId, String actorEmail) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Заявление не найдено"));
        EnrollmentNote note = enrollmentNoteRepository.findByIdAndEnrollment(noteId, enrollment)
                .orElseThrow(() -> new ResourceNotFoundException("Заметка не найдена"));
        UserAccount actor = userAccountRepository.findByEmailIgnoreCase(actorEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Пользователь не найден"));
        if (!note.getAuthor().getId().equals(actor.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("Удалить заметку может только автор или администратор");
        }
        enrollmentNoteRepository.delete(note);
        audit("NOTE_DELETED", enrollment, "Удалена заметка к заявлению");
    }

    private void setTags(Enrollment enrollment, List<String> tags) {
        if (tags == null) return;
        List<String> normalized = tags.stream().filter(item -> item != null && !item.isBlank())
                .map(String::trim)
                .collect(Collectors.collectingAndThen(
                        Collectors.toMap(item -> item.toLowerCase(Locale.ROOT), item -> item, (first, ignored) -> first),
                        map -> new ArrayList<>(map.values())));
        List<EnrollmentTag> existing = enrollmentTagRepository.findByEnrollment(enrollment);
        Set<String> normalizedLower = normalized.stream().map(item -> item.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        for (EnrollmentTag tag : existing) {
            if (!normalizedLower.contains(tag.getName().toLowerCase(Locale.ROOT))) {
                enrollmentTagRepository.delete(tag);
            }
        }
        for (String tag : normalized) {
            if (existing.stream().noneMatch(item -> item.getName().equalsIgnoreCase(tag))) {
                enrollmentTagRepository.save(new EnrollmentTag(enrollment, tag));
            }
        }
    }

    private EnrollmentResponse toResponse(Enrollment enrollment) {
        List<String> tags = enrollment.getTags().stream()
                .sorted(Comparator.comparing(EnrollmentTag::getName))
                .map(EnrollmentTag::getName)
                .collect(Collectors.toList());
        return new EnrollmentResponse(
                enrollment.getId(),
                enrollment.getExternalCode(),
                enrollment.getChildFullName(),
                enrollment.getParentFullName(),
                enrollment.getPhone(),
                enrollment.getEmail(),
                enrollment.getAddress(),
                enrollment.getGroup() != null ? enrollment.getGroup().getId() : null,
                enrollment.getGroup() != null ? enrollment.getGroup().getName() : null,
                enrollment.getStatus(),
                enrollment.getPriorityScore(),
                enrollment.isArchived(),
                enrollment.isHasMedicalNote(),
                priorityLevel(enrollment.getPriorityScore()),
                enrollment.getCreatedAt(),
                enrollment.getUpdatedAt(),
                enrollment.getVersion(),
                tags
        );
    }

    private NoteResponse noteResponse(EnrollmentNote note) {
        return new NoteResponse(note.getId(), note.getAuthor().getId(), note.getAuthor().getName(),
                note.getMessage(), note.isPinned(), note.getCreatedAt(), note.getUpdatedAt());
    }

    private int[] priorityRange(String level) {
        return switch (level.toLowerCase(Locale.ROOT)) {
            case "low", "низкий" -> new int[]{0, 33};
            case "medium", "средний" -> new int[]{34, 66};
            case "high", "высокий" -> new int[]{67, 100};
            default -> throw new IllegalArgumentException("Неизвестный уровень приоритета");
        };
    }

    private String priorityLevel(int value) {
        if (value <= 33) return "LOW";
        if (value <= 66) return "MEDIUM";
        return "HIGH";
    }

    private void validateEditableStatus(EnrollmentStatus status) {
        if (status == EnrollmentStatus.ARCHIVED) {
            throw new IllegalArgumentException("Для архивации используйте отдельную операцию");
        }
    }

    private void audit(String eventType, Enrollment enrollment, String description) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserAccount actor = authentication == null || !authentication.isAuthenticated()
                ? null
                : userAccountRepository.findByEmailIgnoreCase(authentication.getName()).orElse(null);
        auditService.record(actor, eventType, "Enrollment",
                enrollment.getId() == null ? null : enrollment.getId().toString(), description);
    }
}
