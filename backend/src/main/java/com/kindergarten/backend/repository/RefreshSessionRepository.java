package com.kindergarten.backend.repository;

import com.kindergarten.backend.domain.RefreshSession;
import com.kindergarten.backend.domain.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefreshSessionRepository extends JpaRepository<RefreshSession, UUID> {
    Optional<RefreshSession> findByTokenHash(String tokenHash);
    List<RefreshSession> findByUserAccountAndRevokedAtIsNull(UserAccount userAccount);
}
