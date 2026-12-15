package com.kindergarten.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegistrationCodeRequest(
        @NotBlank @Email @Size(max = 200) String email
) {}
