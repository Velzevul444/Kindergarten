package com.kindergarten.backend.dto;

import java.util.List;

public record ImportPreviewResponse(int validRows, int invalidRows, List<RowError> errors) {
    public record RowError(long row, String message) {}
}
