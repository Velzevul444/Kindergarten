package com.kindergarten.backend.dto;

import com.kindergarten.backend.domain.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record UserUpdateRequest(
        @Email @Size(max = 200) String email,
        @Size(max = 150) String name,
        Set<Role> roles,
        Boolean enabled
) {}
