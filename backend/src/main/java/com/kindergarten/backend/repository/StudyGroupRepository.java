package com.kindergarten.backend.repository;

import com.kindergarten.backend.domain.StudyGroup;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface StudyGroupRepository extends JpaRepository<StudyGroup, UUID> {
    Optional<StudyGroup> findByNameIgnoreCase(String name);
}
