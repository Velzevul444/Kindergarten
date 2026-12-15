package com.kindergarten.backend.dto;

import java.util.List;
import java.util.UUID;

public record BulkResult(List<UUID> succeeded, List<BulkFailure> failed) {
    public record BulkFailure(UUID id, String message) {}
}
