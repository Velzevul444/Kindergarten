package com.kindergarten.backend.dto;

public record UserCreatedResponse(UserDto user, String temporaryPassword) {}
