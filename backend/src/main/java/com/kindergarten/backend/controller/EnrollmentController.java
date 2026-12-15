package com.kindergarten.backend.controller;

import com.kindergarten.backend.domain.EnrollmentStatus;
import com.kindergarten.backend.dto.BulkRequest;
import com.kindergarten.backend.dto.EnrollmentRequest;
import com.kindergarten.backend.dto.EnrollmentResponse;
import com.kindergarten.backend.dto.NoteRequest;
import com.kindergarten.backend.dto.NoteResponse;
import com.kindergarten.backend.dto.NoteUpdateRequest;
import com.kindergarten.backend.dto.BulkResult;
import com.kindergarten.backend.dto.ImportPreviewResponse;
import com.kindergarten.backend.service.CsvImportExportService;
import com.kindergarten.backend.service.EnrollmentService;
import com.kindergarten.backend.service.BybitPayService;
import com.kindergarten.backend.dto.BybitPaymentResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class EnrollmentController {
    private static final long MAX_IMPORT_BYTES = 5 * 1024 * 1024;
    private final EnrollmentService enrollmentService;
    private final CsvImportExportService csvImportExportService;
    private final BybitPayService paymentService;
    @Value("${app.bybit-pay.preview:true}")
    private boolean paymentPreview;

    public EnrollmentController(EnrollmentService enrollmentService, CsvImportExportService csvImportExportService,
            BybitPayService paymentService) {
        this.enrollmentService = enrollmentService;
        this.csvImportExportService = csvImportExportService;
        this.paymentService = paymentService;
    }

    @GetMapping("/items")
    public Page<EnrollmentResponse> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UUID groupId,
            @RequestParam(required = false) EnrollmentStatus status,
            @RequestParam(required = false) Boolean archived,
            @RequestParam(required = false) Boolean hasMedicalNote,
            @RequestParam(required = false) Integer minPriority,
            @RequestParam(required = false) Integer maxPriority,
            @RequestParam(required = false) String priorityLevel,
            @RequestParam(required = false) String tag,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {
        if (page < 0 || size < 1) {
            throw new IllegalArgumentException("Номер страницы должен быть неотрицательным, размер страницы — положительным");
        }
        if (!List.of("createdAt", "updatedAt", "externalCode", "childFullName", "priorityScore", "status").contains(sortBy)) {
            throw new IllegalArgumentException("Сортировка по этому полю недоступна");
        }
        Sort sort = direction.equalsIgnoreCase("asc") ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
        if (minPriority != null && (minPriority < 0 || minPriority > 100)
                || maxPriority != null && (maxPriority < 0 || maxPriority > 100)) {
            throw new IllegalArgumentException("Приоритет должен быть в диапазоне от 0 до 100");
        }
        return enrollmentService.findAll(q, groupId, status, archived, hasMedicalNote, minPriority, maxPriority,
                priorityLevel, tag, PageRequest.of(page, Math.min(size, 100), sort));
    }

    @GetMapping("/items/{id}")
    public EnrollmentResponse get(@PathVariable UUID id) {
        return enrollmentService.getById(id);
    }

    @PostMapping("/items")
    @PreAuthorize("hasRole('EDITOR')")
    public ResponseEntity<EnrollmentResponse> create(@Valid @RequestBody EnrollmentRequest request) {
        return ResponseEntity.ok(enrollmentService.create(request));
    }

    @PutMapping("/items/{id}")
    @PreAuthorize("hasRole('EDITOR')")
    public ResponseEntity<EnrollmentResponse> update(@PathVariable UUID id, @Valid @RequestBody EnrollmentRequest request) {
        return ResponseEntity.ok(enrollmentService.update(id, request));
    }

    @DeleteMapping("/items/{id}")
    @PreAuthorize("hasRole('EDITOR')")
    public ResponseEntity<Void> archive(@PathVariable UUID id) {
        enrollmentService.archive(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/items/{id}/restore")
    @PreAuthorize("hasRole('EDITOR')")
    public ResponseEntity<Void> restore(@PathVariable UUID id) {
        enrollmentService.restore(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/items/{id}/permanent")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> permanentDelete(@PathVariable UUID id) {
        enrollmentService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/items/{id}/payment")
    @PreAuthorize("hasAnyRole('EDITOR', 'ADMIN')")
    public ResponseEntity<BybitPaymentResponse> androidPayment(@PathVariable UUID id) {
        return paymentService.androidPayment(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.<BybitPaymentResponse>noContent().build());
    }

    @PostMapping("/items/{id}/payment")
    @PreAuthorize("hasAnyRole('EDITOR', 'ADMIN')")
    public BybitPaymentResponse startAndroidPayment(
            @PathVariable UUID id,
            jakarta.servlet.http.HttpServletRequest request,
            @RequestHeader(value = "X-Device-ID", defaultValue = "android") String device) {
        if (paymentPreview) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Реальные платежи отключены: сервер работает в режиме предпросмотра.");
        }
        return paymentService.startAndroidPayment(
                id,
                device,
                java.util.Objects.toString(request.getHeader("User-Agent"), "android"),
                request.getRemoteAddr());
    }

    @PostMapping("/items/bulk")
    @PreAuthorize("hasRole('EDITOR')")
    public ResponseEntity<BulkResult> bulk(@Valid @RequestBody BulkRequest request) {
        if (request.action() == null) throw new IllegalArgumentException("Action is required");
        return ResponseEntity.ok(enrollmentService.bulk(request.ids(), request.action(), request.status(), request.tag()));
    }

    @GetMapping("/items/export")
    public ResponseEntity<String> exportCsv(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UUID groupId,
            @RequestParam(required = false) EnrollmentStatus status,
            @RequestParam(required = false) Boolean archived,
            @RequestParam(required = false) Boolean hasMedicalNote,
            @RequestParam(required = false) Integer minPriority,
            @RequestParam(required = false) Integer maxPriority,
            @RequestParam(required = false) String priorityLevel,
            @RequestParam(required = false) String tag) {
        String csv = csvImportExportService.exportCsv(q, groupId, status, archived, hasMedicalNote, minPriority,
                maxPriority, priorityLevel, tag);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=items.csv")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(csv);
    }

    @PostMapping("/items/import/preview")
    public ResponseEntity<ImportPreviewResponse> previewImport(@RequestBody String csvText) {
        return ResponseEntity.ok(csvImportExportService.previewCsv(csvText));
    }

    @PostMapping(value = "/items/import/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImportPreviewResponse> previewImportFile(@RequestPart("file") MultipartFile file) {
        return ResponseEntity.ok(csvImportExportService.previewCsv(readCsv(file)));
    }

    @PostMapping("/items/import/apply")
    @PreAuthorize("hasRole('EDITOR')")
    public ResponseEntity<Integer> applyImport(@RequestBody String csvText, @RequestParam(defaultValue = "false") boolean updateExisting) {
        return ResponseEntity.ok(csvImportExportService.applyCsv(csvText, updateExisting));
    }

    @PostMapping(value = "/items/import/apply", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('EDITOR')")
    public ResponseEntity<Integer> applyImportFile(
            @RequestPart("file") MultipartFile file,
            @RequestParam(defaultValue = "false") boolean updateExisting) {
        return ResponseEntity.ok(csvImportExportService.applyCsv(readCsv(file), updateExisting));
    }

    @GetMapping("/items/{id}/notes")
    public List<NoteResponse> notes(@PathVariable UUID id) {
        return enrollmentService.getNotes(id);
    }

    @PostMapping("/items/{id}/notes")
    @PreAuthorize("hasRole('EDITOR')")
    public ResponseEntity<NoteResponse> addNote(@PathVariable UUID id, @Valid @RequestBody NoteRequest request) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return ResponseEntity.ok(enrollmentService.addNote(id, email, request));
    }

    @PutMapping("/items/{id}/notes/{noteId}")
    @PreAuthorize("hasRole('EDITOR')")
    public ResponseEntity<NoteResponse> updateNote(
            @PathVariable UUID id,
            @PathVariable UUID noteId,
            @Valid @RequestBody NoteUpdateRequest request) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return ResponseEntity.ok(enrollmentService.updateNote(id, noteId, email, request));
    }

    @DeleteMapping("/items/{id}/notes/{noteId}")
    @PreAuthorize("hasRole('EDITOR')")
    public ResponseEntity<Void> deleteNote(@PathVariable UUID id, @PathVariable UUID noteId) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        enrollmentService.deleteNote(id, noteId, email);
        return ResponseEntity.noContent().build();
    }

    private String readCsv(MultipartFile file) {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("Выберите непустой CSV-файл");
        }
        if (file.getSize() > MAX_IMPORT_BYTES) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.PAYLOAD_TOO_LARGE, "Размер CSV-файла не должен превышать 5 МБ");
        }
        try {
            return new String(file.getBytes(), StandardCharsets.UTF_8);
        } catch (IOException error) {
            throw new IllegalArgumentException("Не удалось прочитать CSV-файл", error);
        }
    }
}
