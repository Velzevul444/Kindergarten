package com.kindergarten.backend.dto;

import com.kindergarten.backend.domain.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record UserCreateRequest(
        @NotBlank @Email @Size(max = 200) String email,
        @NotBlank @Size(max = 150) String name,
        Set<Role> roles
) {}
