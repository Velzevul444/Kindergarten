package com.kindergarten.backend.service;

import com.kindergarten.backend.domain.Enrollment;
import com.kindergarten.backend.domain.EnrollmentStatus;
import com.kindergarten.backend.dto.ImportPreviewResponse;
import com.kindergarten.backend.repository.EnrollmentRepository;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class CsvImportExportService {
    private static final List<String> HEADERS =
            List.of("externalCode", "childFullName", "parentFullName", "status", "priorityScore");

    private final EnrollmentRepository enrollmentRepository;
    private final EnrollmentService enrollmentService;

    public CsvImportExportService(EnrollmentRepository enrollmentRepository, EnrollmentService enrollmentService) {
        this.enrollmentRepository = enrollmentRepository;
        this.enrollmentService = enrollmentService;
    }

    @Transactional(readOnly = true)
    public String exportCsv(
            String q,
            java.util.UUID groupId,
            EnrollmentStatus status,
            Boolean archived,
            Boolean hasMedicalNote,
            Integer minPriority,
            Integer maxPriority,
            String priorityLevel,
            String tag) {
        var records = enrollmentService.findAll(q, groupId, status, archived, hasMedicalNote,
                minPriority, maxPriority, priorityLevel, tag,
                org.springframework.data.domain.Pageable.unpaged(Sort.by(Sort.Direction.DESC, "createdAt")));
        StringWriter output = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(output, CSVFormat.DEFAULT.builder().setHeader(HEADERS.toArray(String[]::new)).build())) {
            for (var item : records.getContent()) {
                printer.printRecord(
                        item.externalCode(),
                        item.childFullName(),
                        item.parentFullName(),
                        item.status(),
                        item.priorityScore());
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Не удалось сформировать CSV", ex);
        }
        return output.toString();
    }

    public ImportPreviewResponse previewCsv(String csvText) {
        List<ImportPreviewResponse.RowError> errors = new ArrayList<>();
        int validRows = 0;
        Set<String> seenCodes = new HashSet<>();

        try (CSVParser parser = parser(csvText)) {
            if (!parser.getHeaderNames().equals(HEADERS)) {
                return new ImportPreviewResponse(0, 1, List.of(
                        new ImportPreviewResponse.RowError(1, "Ожидаются столбцы: " + String.join(",", HEADERS))));
            }
            for (CSVRecord record : parser) {
                List<String> rowErrors = validateRecord(record);
                String code = record.get("externalCode").trim().toLowerCase(Locale.ROOT);
                if (!code.isBlank() && !seenCodes.add(code)) rowErrors.add("Повторяется код в файле");
                if (rowErrors.isEmpty()) validRows++;
                else errors.add(new ImportPreviewResponse.RowError(record.getRecordNumber() + 1,
                        String.join("; ", rowErrors)));
            }
        } catch (IOException | IllegalArgumentException ex) {
            errors.add(new ImportPreviewResponse.RowError(1, "Не удалось прочитать CSV: " + ex.getMessage()));
        }

        return new ImportPreviewResponse(validRows, errors.size(), List.copyOf(errors));
    }

    @Transactional
    public int applyCsv(String csvText, boolean updateExisting) {
        ImportPreviewResponse preview = previewCsv(csvText);
        if (preview.invalidRows() != 0) {
            throw new IllegalArgumentException("Сначала исправьте ошибки CSV. Некорректных строк: " + preview.invalidRows());
        }

        int changed = 0;
        try (CSVParser parser = parser(csvText)) {
            for (CSVRecord record : parser) {
                String code = record.get("externalCode").trim();
                Enrollment existing = enrollmentRepository.findByExternalCodeIgnoreCase(code).orElse(null);
                if (existing != null && !updateExisting) continue;

                if (existing == null) {
                    existing = new Enrollment();
                    existing.setExternalCode(code);
                }
                existing.setChildFullName(record.get("childFullName").trim());
                existing.setParentFullName(record.get("parentFullName").trim());
                existing.setStatus(EnrollmentStatus.valueOf(record.get("status").trim().toUpperCase(Locale.ROOT)));
                existing.setPriorityScore(Integer.parseInt(record.get("priorityScore").trim()));
                existing.setArchived(false);
                existing.setUpdatedAt(java.time.LocalDateTime.now());
                if (existing.getGroup() == null) {
                    existing.setGroup(enrollmentService.getDefaultGroup());
                }
                enrollmentRepository.save(existing);
                changed++;
            }
        } catch (IOException ex) {
            throw new IllegalArgumentException("Не удалось применить CSV", ex);
        }
        return changed;
    }

    private CSVParser parser(String csvText) throws IOException {
        if (csvText == null || csvText.isBlank()) {
            throw new IllegalArgumentException("CSV пуст");
        }
        return CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setIgnoreEmptyLines(true)
                .setTrim(true)
                .build()
                .parse(new StringReader(csvText));
    }

    private List<String> validateRecord(CSVRecord record) {
        List<String> errors = new ArrayList<>();
        if (record.size() != HEADERS.size()) {
            errors.add("Ожидается " + HEADERS.size() + " столбцов");
            return errors;
        }
        if (record.get("externalCode").isBlank() || record.get("externalCode").length() > 80) {
            errors.add("Код обязателен и должен быть не длиннее 80 символов");
        }
        if (record.get("childFullName").isBlank() || record.get("childFullName").length() > 200) {
            errors.add("Имя ребенка обязательно и должно быть не длиннее 200 символов");
        }
        if (record.get("parentFullName").isBlank() || record.get("parentFullName").length() > 200) {
            errors.add("Имя родителя обязательно и должно быть не длиннее 200 символов");
        }
        try {
            if (EnrollmentStatus.valueOf(record.get("status").trim().toUpperCase(Locale.ROOT)) == EnrollmentStatus.ARCHIVED) {
                errors.add("Статус ARCHIVED назначается операцией архивации");
            }
        } catch (IllegalArgumentException ex) {
            errors.add("Неизвестный статус");
        }
        try {
            int priority = Integer.parseInt(record.get("priorityScore").trim());
            if (priority < 0 || priority > 100) errors.add("Приоритет должен быть от 0 до 100");
        } catch (NumberFormatException ex) {
            errors.add("Приоритет должен быть целым числом");
        }
        return errors;
    }
}
