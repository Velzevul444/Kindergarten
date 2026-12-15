package com.kindergarten.backend.repository;

import com.kindergarten.backend.domain.Enrollment;
import com.kindergarten.backend.domain.EnrollmentNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;
import java.util.Optional;

public interface EnrollmentNoteRepository extends JpaRepository<EnrollmentNote, UUID> {
    List<EnrollmentNote> findByEnrollmentOrderByCreatedAtDesc(Enrollment enrollment);
    Optional<EnrollmentNote> findByIdAndEnrollment(UUID id, Enrollment enrollment);
}
