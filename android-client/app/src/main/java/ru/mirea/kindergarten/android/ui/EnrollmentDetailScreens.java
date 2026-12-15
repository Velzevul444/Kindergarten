package ru.mirea.kindergarten.android.ui;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import ru.mirea.kindergarten.android.model.Models;
import ru.mirea.kindergarten.android.util.EnrollmentPresentation;

final class EnrollmentDetailScreens {
    private final MainActivity host;

    EnrollmentDetailScreens(MainActivity host) {
        this.host = host;
    }

    void showEnrollment(String id) {
        host.execute(host.api.item(id), item -> {
            if (item == null) {
                host.showError("Заявление не найдено.");
                return;
            }
            LinearLayout content = host.page("Карточка заявления",
                    () -> host.showItems(host.itemPage), true);
            Ui.add(content, Ui.heading(host, item.childFullName), host);
            addDetail(content, "Код", item.externalCode);
            addDetail(content, "Родитель", item.parentFullName);
            addDetail(content, "Телефон", item.phone);
            addDetail(content, "Почта", item.email);
            addDetail(content, "Адрес", item.address);
            addDetail(content, "Группа", item.groupName);
            addDetail(content, "Статус", EnrollmentPresentation.status(item.status));
            addDetail(content, "Приоритет",
                    item.priorityScore + " · " + EnrollmentPresentation.priorityLevel(item.priorityScore));
            addDetail(content, "Медицинская отметка", item.hasMedicalNote ? "Есть" : "Нет");
            addDetail(content, "Теги", item.tags == null ? "" : String.join(", ", item.tags));
            addDetail(content, "Создано", EnrollmentPresentation.formatDate(item.createdAt));
            addDetail(content, "Изменено", EnrollmentPresentation.formatDate(item.updatedAt));
            addDetail(content, "Версия", String.valueOf(item.version));
            LinearLayout actions = Ui.horizontal(host);
            if (host.canEdit()) {
                if (!item.archived) {
                    Ui.addWeighted(actions, Ui.button(host, "Изменить",
                            () -> showEnrollmentForm(item)), host);
                }
                Ui.addWeighted(actions, Ui.button(host, item.archived ? "Восстановить" : "Архивировать",
                        () -> archiveOrRestore(item)), host);
            }
            if (host.isAdmin() && item.archived) {
                Ui.addWeighted(actions, Ui.button(host, "Удалить окончательно",
                        () -> confirmPermanentDelete(item)), host);
            }
            Ui.add(content, actions, host);
            if (host.canEdit() && !item.archived) {
                String label = item.groupId == null ? "Назначить группу" : "Изменить группу";
                Ui.add(content, Ui.button(host, label, () -> showGroupAssignment(item)), host);
            }
            Ui.gap(content, host, 12);
            showPayment(content, item);
            Ui.gap(content, host, 12);
            Ui.add(content, Ui.heading(host, "Заметки"), host);
            if (host.canEdit()) {
                Ui.add(content, Ui.button(host, "Добавить заметку",
                        () -> editNote(item, null)), host);
            }
            loadNotes(content, item);
        });
    }

    private void showGroupAssignment(Models.Enrollment item) {
        host.execute(host.api.references(true), groups -> {
            List<Models.Group> available = new ArrayList<>();
            if (groups != null) {
                for (Models.Group group : groups) {
                    if (group.active || group.id.equals(item.groupId)) available.add(group);
                }
            }
            if (available.isEmpty()) {
                host.showError("Нет активных групп. Сначала создайте группу в справочнике.");
                return;
            }
            String[] labels = available.stream().map(group -> group.name).toArray(String[]::new);
            int current = 0;
            for (int i = 0; i < available.size(); i++) {
                if (available.get(i).id.equals(item.groupId)) {
                    current = i;
                    break;
                }
            }
            int[] selected = {current};
            new AlertDialog.Builder(host).setTitle("Группа заявления")
                    .setSingleChoiceItems(labels, current, (dialog, which) -> selected[0] = which)
                    .setNegativeButton("Отмена", null)
                    .setPositiveButton("Сохранить", (dialog, which) -> {
                        Models.Group group = available.get(selected[0]);
                        Models.EnrollmentRequest request = new Models.EnrollmentRequest();
                        request.externalCode = item.externalCode;
                        request.childFullName = item.childFullName;
                        request.parentFullName = item.parentFullName;
                        request.phone = item.phone;
                        request.email = item.email;
                        request.address = item.address;
                        request.groupId = group.id;
                        request.status = item.status;
                        request.priorityScore = item.priorityScore;
                        request.hasMedicalNote = item.hasMedicalNote;
                        request.tags = item.tags == null ? new ArrayList<>() : new ArrayList<>(item.tags);
                        request.version = item.version;
                        host.execute(host.api.updateItem(item.id, request),
                                saved -> showEnrollment(saved.id));
                    }).show();
        });
    }

    private void showPayment(LinearLayout content, Models.Enrollment item) {
        if (!host.canEdit()) return;
        MaterialCardView card = Ui.card(host);
        LinearLayout panel = Ui.vertical(host);
        panel.setPadding(Ui.dp(host, 16), Ui.dp(host, 12), Ui.dp(host, 16), Ui.dp(host, 12));
        card.addView(panel);
        Ui.add(content, card, host);
        Ui.add(panel, Ui.heading(host, "Оплата через Bybit Pay"), host);
        Ui.add(panel, Ui.text(host, "Загрузка настроек оплаты…", 14), host);
        host.execute(host.api.paymentSettings(), settings -> {
            if (settings == null) {
                host.showError("Сервер не вернул настройки оплаты.");
                return;
            }
            host.execute(host.api.itemPayment(item.id),
                    payment -> renderPayment(panel, item, settings, payment));
        });
    }

    private void renderPayment(
            LinearLayout panel, Models.Enrollment item,
            Models.PaymentSettings settings, Models.Payment payment) {
        panel.removeAllViews();
        Ui.add(panel, Ui.heading(host, "Оплата через Bybit Pay"), host);
        Ui.add(panel, Ui.pill(host,
                settings.preview ? "ПРЕДПРОСМОТР · БЕЗ СПИСАНИЯ" : "РЕАЛЬНЫЙ ПЛАТЁЖ",
                settings.preview), host);
        String amount = payment != null && !EnrollmentPresentation.isBlank(payment.amount)
                ? payment.amount : settings.amount;
        String currency = payment != null && !EnrollmentPresentation.isBlank(payment.currency)
                ? payment.currency : settings.currency;
        Ui.add(panel, Ui.text(host, "К оплате: " + (amount == null ? "—" : amount)
                + " " + (currency == null ? "" : currency), 16), host);

        if (payment != null) {
            Ui.add(panel, Ui.text(host, "Статус: " + paymentStatus(payment.status), 14), host);
            if ("succeeded".equals(payment.status)) {
                Ui.add(panel, Ui.pill(host, "ОПЛАЧЕНО", true), host);
            }
        } else if (item.archived) {
            Ui.add(panel, Ui.text(host, "Оплата недоступна для архивного заявления.", 14), host);
        } else if (settings.preview) {
            Ui.add(panel, Ui.text(host,
                    "Это демонстрационный режим: деньги не списываются, заявление не оплачивается.", 14), host);
            Ui.add(panel, Ui.button(host, "Посмотреть предпросмотр", () ->
                    new AlertDialog.Builder(host).setTitle("Предпросмотр оплаты")
                            .setMessage("Переход к Bybit будет доступен после настройки реального платежа на сервере. Сейчас оплата не создаётся.")
                            .setPositiveButton("Понятно", null).show()), host);
        } else {
            Ui.add(panel, Ui.button(host, "Оплатить через Bybit →", () ->
                    host.execute(host.api.startItemPayment(item.id, UUID.randomUUID().toString()), started -> {
                        renderPayment(panel, item, settings, started);
                        if (started != null && !EnrollmentPresentation.isBlank(started.confirmationUrl)) {
                            openPaymentLink(started.confirmationUrl);
                        }
                    })), host);
        }

        if (payment != null && "pending".equals(payment.status)) {
            if (!EnrollmentPresentation.isBlank(payment.confirmationUrl)) {
                Ui.add(panel, Ui.button(host, "Открыть Bybit",
                        () -> openPaymentLink(payment.confirmationUrl)), host);
            }
            Ui.add(panel, Ui.button(host, "Проверить оплату", () ->
                    host.execute(host.api.paymentStatus(payment.id), updated ->
                            renderPayment(panel, item, settings, updated))), host);
        }

        Ui.add(panel, Ui.button(host, "Проверить подключение Bybit", () ->
                host.execute(host.api.bybitConnection(), result -> {
                    String message = result != null && result.connected && result.retCode == 0
                            ? "Связь с Bybit подтверждена. Проверка не списывает деньги и не оплачивает заявление."
                            : "Связь с Bybit не подтверждена.";
                    new AlertDialog.Builder(host).setTitle("Проверка Bybit")
                            .setMessage(message).setPositiveButton("OK", null).show();
                })), host);
    }

    private String paymentStatus(String status) {
        if (status == null) return "Неизвестен";
        return switch (status) {
            case "pending" -> "Ожидает оплаты";
            case "succeeded" -> "Оплачен";
            case "canceled" -> "Счёт закрыт";
            case "refunding" -> "Возврат обрабатывается";
            case "refunded" -> "Возвращён";
            default -> status;
        };
    }

    private void openPaymentLink(String value) {
        try {
            java.net.URI validated = ru.mirea.kindergarten.android.util.PaymentLink.validate(value);
            host.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(validated.toString())));
        } catch (IllegalArgumentException | ActivityNotFoundException error) {
            host.showError(error.getMessage() == null
                    ? "На устройстве нет приложения для открытия оплаты." : error.getMessage());
        }
    }

    private void addDetail(LinearLayout content, String label, String value) {
        Ui.add(content, Ui.text(host, label + ": "
                + (EnrollmentPresentation.isBlank(value) ? "—" : value), 15), host);
    }

    private void loadNotes(LinearLayout content, Models.Enrollment item) {
        host.execute(host.api.notes(item.id), notes -> {
            if (notes == null || notes.isEmpty()) {
                Ui.add(content, Ui.text(host, "Заметок пока нет.", 14), host);
                return;
            }
            for (Models.Note note : notes) {
                LinearLayout card = Ui.vertical(host);
                card.setPadding(Ui.dp(host, 8), Ui.dp(host, 8), Ui.dp(host, 8), Ui.dp(host, 8));
                Ui.add(card, Ui.heading(host, (note.pinned ? "📌 " : "") + note.authorName), host);
                Ui.add(card, Ui.text(host, note.message, 15), host);
                Ui.add(card, Ui.text(host, EnrollmentPresentation.formatDate(note.createdAt), 12), host);
                if (host.canEdit() && host.currentUser.id != null
                        && host.currentUser.id.equals(note.authorId)) {
                    LinearLayout noteActions = Ui.horizontal(host);
                    Ui.addWeighted(noteActions, Ui.button(host, "Изменить",
                            () -> editNote(item, note)), host);
                    Ui.addWeighted(noteActions, Ui.button(host, "Удалить",
                            () -> confirmDeleteNote(item, note)), host);
                    Ui.add(card, noteActions, host);
                }
                Ui.add(content, card, host);
            }
        });
    }

    private void editNote(Models.Enrollment item, Models.Note note) {
        LinearLayout form = Ui.vertical(host);
        EditText message = Ui.input(host, "Текст заметки");
        message.setSingleLine(false);
        message.setMinLines(3);
        message.setText(note == null ? "" : note.message);
        CheckBox pinned = new CheckBox(host);
        pinned.setText("Закрепить заметку");
        pinned.setChecked(note != null && note.pinned);
        Ui.add(form, message, host);
        Ui.add(form, pinned, host);
        new AlertDialog.Builder(host).setTitle(note == null ? "Новая заметка" : "Изменение заметки")
                .setView(form).setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (dialog, which) -> {
                    String value = message.getText().toString().trim();
                    if (value.trim().isEmpty()) {
                        host.showError("Введите текст заметки.");
                        return;
                    }
                    Models.NoteRequest request = new Models.NoteRequest(value, pinned.isChecked());
                    if (note == null) {
                        host.execute(host.api.createNote(item.id, request), result -> showEnrollment(item.id));
                    } else {
                        host.execute(host.api.updateNote(item.id, note.id, request),
                                result -> showEnrollment(item.id));
                    }
                }).show();
    }

    private void confirmDeleteNote(Models.Enrollment item, Models.Note note) {
        new AlertDialog.Builder(host).setTitle("Удалить заметку?")
                .setMessage("Это действие нельзя отменить.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Удалить", (dialog, which) ->
                        host.execute(host.api.deleteNote(item.id, note.id),
                                result -> showEnrollment(item.id)))
                .show();
    }

    private void archiveOrRestore(Models.Enrollment item) {
        retrofit2.Call<Void> call = item.archived
                ? host.api.restoreItem(item.id) : host.api.archiveItem(item.id);
        host.execute(call, result -> showEnrollment(item.id));
    }

    private void confirmPermanentDelete(Models.Enrollment item) {
        new AlertDialog.Builder(host).setTitle("Удалить заявление окончательно?")
                .setMessage("Восстановить запись будет невозможно.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Удалить", (dialog, which) ->
                        host.execute(host.api.deleteItem(item.id),
                                result -> host.showItems(host.itemPage)))
                .show();
    }

    void showEnrollmentForm(Models.Enrollment existing) {
        host.execute(host.api.references(existing != null), groups -> {
            List<Models.Group> allGroups = groups == null ? new ArrayList<>() : groups;
            List<Models.Group> activeGroups = allGroups.stream()
                    .filter(group -> group.active || (existing != null && group.id.equals(existing.groupId)))
                    .collect(Collectors.toList());
            if (activeGroups.isEmpty()) {
                host.showError("Сначала добавьте активную группу в справочник.");
                return;
            }
            LinearLayout content = host.page(existing == null ? "Новое заявление" : "Изменение заявления",
                    () -> {
                        if (existing == null) host.showItems(host.itemPage);
                        else host.showEnrollment(existing.id);
                    }, true);
            EditText code = Ui.input(host, "Код заявления");
            EditText child = Ui.input(host, "ФИО ребёнка");
            EditText parent = Ui.input(host, "ФИО родителя");
            EditText phone = Ui.input(host, "Телефон", InputType.TYPE_CLASS_PHONE);
            EditText email = Ui.input(host, "Электронная почта",
                    InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
            EditText address = Ui.input(host, "Адрес");
            EditText priority = Ui.input(host, "Приоритет 0–100", InputType.TYPE_CLASS_NUMBER);
            EditText tags = Ui.input(host, "Теги через запятую");
            CheckBox medical = new CheckBox(host);
            medical.setText("Есть медицинская отметка");
            Spinner group = Ui.spinner(host, activeGroups.stream()
                    .map(value -> value.name).toArray(String[]::new));
            Spinner status = Ui.spinner(host, MainActivity.STATUSES);

            if (existing != null) {
                code.setText(existing.externalCode);
                child.setText(existing.childFullName);
                parent.setText(existing.parentFullName);
                phone.setText(existing.phone);
                email.setText(existing.email);
                address.setText(existing.address);
                priority.setText(Integer.toString(existing.priorityScore));
                tags.setText(existing.tags == null ? "" : String.join(", ", existing.tags));
                medical.setChecked(existing.hasMedicalNote);
                for (int i = 0; i < activeGroups.size(); i++) {
                    if (activeGroups.get(i).id.equals(existing.groupId)) group.setSelection(i);
                }
                int statusIndex = Arrays.asList(MainActivity.STATUSES).indexOf(existing.status);
                if (statusIndex >= 0) status.setSelection(statusIndex);
            }

            addField(content, "Код", code);
            addField(content, "ФИО ребёнка", child);
            addField(content, "ФИО родителя", parent);
            addField(content, "Телефон", phone);
            addField(content, "Электронная почта", email);
            addField(content, "Адрес", address);
            addField(content, "Группа", group);
            addField(content, "Статус", status);
            addField(content, "Числовой приоритет", priority);
            addField(content, "Теги", tags);
            Ui.add(content, medical, host);
            Ui.add(content, Ui.button(host, "Сохранить", () -> {
                if (EnrollmentPresentation.isBlank(code.getText().toString())
                        || EnrollmentPresentation.isBlank(child.getText().toString())
                        || EnrollmentPresentation.isBlank(parent.getText().toString())) {
                    host.showError("Заполните код, ФИО ребёнка и ФИО родителя.");
                    return;
                }
                int score;
                try {
                    score = Integer.parseInt(priority.getText().toString().trim());
                    if (score < 0 || score > 100) throw new NumberFormatException();
                } catch (NumberFormatException error) {
                    priority.setError("Введите число от 0 до 100");
                    return;
                }
                Models.EnrollmentRequest request = new Models.EnrollmentRequest();
                request.externalCode = code.getText().toString().trim();
                request.childFullName = child.getText().toString().trim();
                request.parentFullName = parent.getText().toString().trim();
                request.phone = host.optional(phone);
                request.email = host.optional(email);
                request.address = host.optional(address);
                request.groupId = activeGroups.get(group.getSelectedItemPosition()).id;
                request.status = MainActivity.STATUSES[status.getSelectedItemPosition()];
                request.priorityScore = score;
                request.hasMedicalNote = medical.isChecked();
                request.tags = Arrays.stream(tags.getText().toString().split(","))
                        .map(String::trim).filter(value -> !value.trim().isEmpty()).distinct()
                        .collect(Collectors.toList());
                if (existing == null) {
                    host.execute(host.api.createItem(request), saved -> showEnrollment(saved.id));
                } else {
                    request.version = existing.version;
                    host.execute(host.api.updateItem(existing.id, request),
                            saved -> showEnrollment(saved.id));
                }
            }), host);
        });
    }

    private void addField(LinearLayout parent, String label, View field) {
        Ui.add(parent, Ui.text(host, label, 13), host);
        Ui.add(parent, field, host);
    }
}
