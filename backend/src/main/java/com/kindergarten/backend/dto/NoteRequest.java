package com.kindergarten.backend.dto;

import jakarta.validation.constraints.NotBlank;

public record NoteRequest(@NotBlank String message, boolean pinned) {}
