package com.kindergarten.backend.repository;

import com.kindergarten.backend.domain.Enrollment;
import com.kindergarten.backend.domain.EnrollmentTag;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EnrollmentTagRepository extends JpaRepository<EnrollmentTag, UUID> {
    List<EnrollmentTag> findByEnrollment(Enrollment enrollment);
    void deleteByEnrollmentAndName(Enrollment enrollment, String name);
}
