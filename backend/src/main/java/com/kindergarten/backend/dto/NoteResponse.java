package com.kindergarten.backend.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record NoteResponse(
        UUID id,
        UUID authorId,
        String authorName,
        String message,
        boolean pinned,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
