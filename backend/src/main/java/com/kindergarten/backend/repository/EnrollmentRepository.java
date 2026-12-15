package com.kindergarten.backend.repository;

import com.kindergarten.backend.domain.Enrollment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;
import java.util.Optional;

public interface EnrollmentRepository extends JpaRepository<Enrollment, UUID>, JpaSpecificationExecutor<Enrollment> {
    boolean existsByExternalCodeIgnoreCase(String externalCode);
    boolean existsByExternalCodeIgnoreCaseAndIdNot(String externalCode, UUID id);
    Optional<Enrollment> findByExternalCodeIgnoreCase(String externalCode);
}
