package com.kindergarten.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegistrationRequest(
        @NotBlank @Email @Size(max = 200) String email,
        @NotBlank @Size(max = 150) String name,
        @NotBlank @Size(min = 10, max = 72)
        @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$",
                message = "Пароль должен содержать заглавную и строчную букву и цифру")
        String password,
        @NotBlank @Pattern(regexp = "\\d{6}", message = "Введите шестизначный код из письма")
        String code
) {}
