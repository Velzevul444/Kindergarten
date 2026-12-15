package com.kindergarten.backend.dto;

import com.kindergarten.backend.domain.Role;

import java.util.Set;
import java.util.UUID;

public record UserDto(
        UUID id,
        String email,
        String name,
        boolean enabled,
        boolean passwordChangeRequired,
        Set<Role> roles
) {}
