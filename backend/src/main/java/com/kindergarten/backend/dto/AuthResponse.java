package com.kindergarten.backend.dto;

import java.util.UUID;

public record AuthResponse(
        UUID userId,
        String email,
        String name,
        String accessToken,
        String refreshToken,
        String role,
        boolean passwordChangeRequired
) {}
