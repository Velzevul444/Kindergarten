package com.kindergarten.backend.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record GroupResponse(UUID id, String name, boolean active, LocalDateTime createdAt) {}
