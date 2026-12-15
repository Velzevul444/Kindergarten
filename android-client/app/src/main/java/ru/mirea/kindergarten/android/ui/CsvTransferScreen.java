package ru.mirea.kindergarten.android.ui;

import android.content.ContentResolver;
import android.net.Uri;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import ru.mirea.kindergarten.android.model.Models;

final class CsvTransferScreen {
    private final MainActivity host;

    CsvTransferScreen(MainActivity host) {
        this.host = host;
    }

    void exportCsv() {
        Map<String, String> filters;
        try {
            filters = host.itemFilters();
        } catch (IllegalArgumentException error) {
            host.showError(error.getMessage());
            return;
        }
        host.execute(host.api.exportItems(filters), body -> {
            if (body == null) {
                host.showError("Сервер вернул пустой CSV.");
                return;
            }
            try {
                host.pendingExport = body.bytes();
                host.saveCsvLauncher.launch("enrollments.csv");
            } catch (IOException error) {
                host.showError("Не удалось получить CSV: " + error.getMessage());
            }
        });
    }

    void readCsv(Uri uri) {
        if (uri == null) return;
        ContentResolver resolver = host.getContentResolver();
        try (InputStream input = resolver.openInputStream(uri);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (input == null) {
                host.showError("Не удалось открыть выбранный файл.");
                return;
            }
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (output.size() + count > 5 * 1024 * 1024) {
                    host.showError("CSV-файл больше 5 МБ.");
                    return;
                }
                output.write(buffer, 0, count);
            }
            host.pendingImport = new String(output.toByteArray(), StandardCharsets.UTF_8);
            previewCsv(host.pendingImport);
        } catch (IOException error) {
            host.showError("Не удалось прочитать CSV: " + error.getMessage());
        }
    }

    private void previewCsv(String csv) {
        host.execute(host.api.previewImport(csvPart(csv)), preview -> {
            if (preview == null) {
                host.showError("Сервер вернул пустой результат проверки CSV.");
                return;
            }
            StringBuilder summary = new StringBuilder("Корректных строк: ").append(preview.validRows)
                    .append("\nОшибочных строк: ").append(preview.invalidRows);
            if (preview.errors != null) {
                for (Models.RowError error : preview.errors) {
                    summary.append("\nСтрока ").append(error.row).append(": ").append(error.message);
                }
            }
            if (preview.invalidRows > 0 || preview.validRows == 0) {
                new AlertDialog.Builder(host).setTitle("Проверка CSV")
                        .setMessage(summary.toString()).setPositiveButton("OK", null).show();
                return;
            }
            new AlertDialog.Builder(host).setTitle("Импорт CSV")
                    .setMessage(summary + "\nВыберите режим импорта.")
                    .setItems(new String[]{"Только новые записи", "Обновлять по внешнему коду"},
                            (dialog, mode) -> applyCsv(csv, mode == 1))
                    .setNegativeButton("Отмена", null).show();
        });
    }

    private void applyCsv(String csv, boolean updateExisting) {
        host.execute(host.api.applyImport(updateExisting, csvPart(csv)), count -> {
            Toast.makeText(host, "Импортировано записей: " + count, Toast.LENGTH_LONG).show();
            host.showItems(0);
        });
    }

    private MultipartBody.Part csvPart(String csv) {
        RequestBody body = RequestBody.create(csv.getBytes(StandardCharsets.UTF_8),
                MediaType.parse("text/csv; charset=utf-8"));
        return MultipartBody.Part.createFormData("file", "enrollments.csv", body);
    }

    void writeCsv(Uri uri) {
        if (uri == null || host.pendingExport == null) return;
        try (OutputStream output = host.getContentResolver().openOutputStream(uri)) {
            if (output == null) {
                host.showError("Системный файловый диалог не открыл файл для записи.");
                return;
            }
            output.write(host.pendingExport);
            host.pendingExport = null;
            Toast.makeText(host, "CSV сохранён.", Toast.LENGTH_SHORT).show();
        } catch (IOException error) {
            host.showError("Не удалось сохранить CSV: " + error.getMessage());
        }
    }
}
