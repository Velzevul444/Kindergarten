package com.kindergarten.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record NoteUpdateRequest(@NotBlank @Size(max = 2000) String message, boolean pinned) {}
