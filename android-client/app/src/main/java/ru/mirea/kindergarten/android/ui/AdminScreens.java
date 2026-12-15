package ru.mirea.kindergarten.android.ui;

import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;

import androidx.appcompat.app.AlertDialog;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import ru.mirea.kindergarten.android.model.Models;
import ru.mirea.kindergarten.android.util.EnrollmentPresentation;

final class AdminScreens {
    private final MainActivity host;

    AdminScreens(MainActivity host) {
        this.host = host;
    }

    void showReferences() {
        LinearLayout content = host.page("Группы детского сада", host::showHome, true);
        Ui.add(content, Ui.text(host, "Загрузка справочника…", 14), host);
        host.execute(host.api.references(true), groups -> {
            content.removeAllViews();
            if (host.canEdit()) {
                Ui.add(content, Ui.button(host, "Добавить группу", () -> editReference(null)), host);
            }
            if (groups == null || groups.isEmpty()) {
                Ui.add(content, Ui.text(host, "Справочник пока пуст.", 14), host);
                return;
            }
            for (Models.Group group : groups) {
                LinearLayout row = Ui.horizontal(host);
                Ui.addWeighted(row, Ui.text(host,
                        group.name + (group.active ? "" : " · отключена"), 15), host);
                if (host.canEdit()) {
                    Ui.addWeighted(row, Ui.button(host, "Изменить",
                            () -> editReference(group)), host);
                    Ui.addWeighted(row, Ui.button(host, group.active ? "Отключить" : "Включить",
                            () -> host.execute(host.api.toggleReference(group.id),
                                    updated -> showReferences())), host);
                }
                Ui.add(content, row, host);
            }
        });
    }

    private void editReference(Models.Group group) {
        EditText name = Ui.input(host, "Название группы");
        if (group != null) name.setText(group.name);
        new AlertDialog.Builder(host).setTitle(group == null ? "Новая группа" : "Изменить группу")
                .setView(name).setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (dialog, which) -> {
                    String value = name.getText().toString().trim();
                    if (value.trim().isEmpty()) {
                        host.showError("Введите название группы.");
                        return;
                    }
                    Map<String, String> request = new HashMap<>();
                    request.put("name", value);
                    if (group == null) {
                        host.execute(host.api.createReference(request), saved -> showReferences());
                    } else {
                        host.execute(host.api.updateReference(group.id, request),
                                saved -> showReferences());
                    }
                }).show();
    }

    void showUsers(int pageNumber) {
        host.userPage = Math.max(0, pageNumber);
        LinearLayout content = host.page("Пользователи", host::showHome, true);
        Ui.add(content, Ui.button(host, "Создать пользователя", this::createUser), host);
        host.execute(host.api.users(host.userPage, 20), result -> {
            if (result == null) return;
            for (Models.User user : result.content) {
                LinearLayout row = Ui.vertical(host);
                Ui.add(row, Ui.heading(host,
                        user.name + (user.enabled ? "" : " · отключён")), host);
                Ui.add(row, Ui.text(host,
                        user.email + " · " + host.rolesText(user.roles), 13), host);
                LinearLayout actions = Ui.horizontal(host);
                Ui.addWeighted(actions, Ui.button(host, "Изменить",
                        () -> editUser(user)), host);
                Ui.addWeighted(actions, Ui.button(host, "Сбросить пароль",
                        () -> resetUserPassword(user)), host);
                Ui.add(row, actions, host);
                Ui.add(content, row, host);
            }
            LinearLayout pager = Ui.horizontal(host);
            Ui.addWeighted(pager, Ui.button(host, "Назад",
                    () -> showUsers(Math.max(0, host.userPage - 1))), host);
            Ui.addWeighted(pager, Ui.text(host, "Страница " + (result.number + 1) + " из "
                    + Math.max(1, result.totalPages) + " · пользователей " + result.totalElements, 13), host);
            Ui.addWeighted(pager, Ui.button(host, "Далее",
                    () -> showUsers(host.userPage + 1)), host);
            Ui.add(content, pager, host);
        });
    }

    private void createUser() {
        LinearLayout form = Ui.vertical(host);
        EditText email = Ui.input(host, "Электронная почта");
        EditText name = Ui.input(host, "Имя");
        CheckBox viewer = roleCheckbox("VIEWER", true);
        CheckBox editor = roleCheckbox("EDITOR", false);
        CheckBox admin = roleCheckbox("ADMIN", false);
        Ui.add(form, email, host);
        Ui.add(form, name, host);
        Ui.add(form, viewer, host);
        Ui.add(form, editor, host);
        Ui.add(form, admin, host);
        new AlertDialog.Builder(host).setTitle("Новый пользователь").setView(form)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Создать", (dialog, which) -> {
                    Set<String> roles = selectedRoles(viewer, editor, admin);
                    if (EnrollmentPresentation.isBlank(email.getText().toString())
                            || EnrollmentPresentation.isBlank(name.getText().toString()) || roles.isEmpty()) {
                        host.showError("Укажите почту, имя и хотя бы одну роль.");
                        return;
                    }
                    host.execute(host.api.createUser(new Models.UserCreate(email.getText().toString().trim(),
                            name.getText().toString().trim(), roles)), created -> {
                        String password = created == null ? "" : created.temporaryPassword;
                        new AlertDialog.Builder(host).setTitle("Пользователь создан")
                                .setMessage("Временный пароль (показывается один раз):\n" + password)
                                .setPositiveButton("OK", null).show();
                        showUsers(host.userPage);
                    });
                }).show();
    }

    private void editUser(Models.User user) {
        LinearLayout form = Ui.vertical(host);
        EditText email = Ui.input(host, "Электронная почта");
        email.setText(user.email);
        EditText name = Ui.input(host, "Имя");
        name.setText(user.name);
        CheckBox viewer = roleCheckbox("VIEWER",
                user.roles != null && user.roles.contains("VIEWER"));
        CheckBox editor = roleCheckbox("EDITOR",
                user.roles != null && user.roles.contains("EDITOR"));
        CheckBox admin = roleCheckbox("ADMIN",
                user.roles != null && user.roles.contains("ADMIN"));
        CheckBox enabled = new CheckBox(host);
        enabled.setText("Учётная запись активна");
        enabled.setChecked(user.enabled);
        Ui.add(form, email, host);
        Ui.add(form, name, host);
        Ui.add(form, viewer, host);
        Ui.add(form, editor, host);
        Ui.add(form, admin, host);
        Ui.add(form, enabled, host);
        new AlertDialog.Builder(host).setTitle("Пользователь").setView(form)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (dialog, which) -> {
                    Set<String> roles = selectedRoles(viewer, editor, admin);
                    if (roles.isEmpty()) {
                        host.showError("У пользователя должна остаться хотя бы одна роль.");
                        return;
                    }
                    host.execute(host.api.updateUser(user.id, new Models.UserUpdate(
                            email.getText().toString().trim(), name.getText().toString().trim(),
                            roles, enabled.isChecked())), updated -> showUsers(host.userPage));
                }).show();
    }

    private CheckBox roleCheckbox(String role, boolean checked) {
        CheckBox checkbox = new CheckBox(host);
        checkbox.setText(role);
        checkbox.setChecked(checked);
        return checkbox;
    }

    private Set<String> selectedRoles(CheckBox viewer, CheckBox editor, CheckBox admin) {
        Set<String> roles = new LinkedHashSet<>();
        if (viewer.isChecked()) roles.add("VIEWER");
        if (editor.isChecked()) roles.add("EDITOR");
        if (admin.isChecked()) roles.add("ADMIN");
        return roles;
    }

    private void resetUserPassword(Models.User user) {
        new AlertDialog.Builder(host).setTitle("Сбросить пароль?")
                .setMessage("Будет создан новый временный пароль, а активные сессии отозваны.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сбросить", (dialog, which) ->
                        host.execute(host.api.resetPassword(user.id), result ->
                                new AlertDialog.Builder(host).setTitle("Новый временный пароль")
                                        .setMessage(result == null
                                                ? "Сервер не вернул пароль." : result.temporaryPassword)
                                        .setPositiveButton("OK", null).show()))
                .show();
    }

    void showAudit(int pageNumber, String query) {
        host.auditPage = Math.max(0, pageNumber);
        host.auditQuery = query == null ? "" : query;
        LinearLayout content = host.page("Журнал аудита", host::showHome, true);
        EditText search = Ui.input(host, "Поиск по событиям");
        search.setText(host.auditQuery);
        Ui.add(content, search, host);
        Ui.add(content, Ui.button(host, "Найти",
                () -> showAudit(0, search.getText().toString().trim())), host);
        host.execute(host.api.audit(EnrollmentPresentation.isBlank(host.auditQuery)
                ? null : host.auditQuery, host.auditPage, 20), result -> {
            if (result == null) return;
            for (Models.AuditEvent event : result.content) {
                Ui.add(content, Ui.heading(host,
                        event.eventType + " · " + event.entityType), host);
                Ui.add(content, Ui.text(host,
                        event.userEmail + " · " + EnrollmentPresentation.formatDate(event.occurredAt), 13), host);
                Ui.add(content, Ui.text(host, event.description, 14), host);
                if (event.correlationId != null) {
                    Ui.add(content, Ui.text(host, "Correlation ID: " + event.correlationId, 12), host);
                }
                Ui.gap(content, host, 8);
            }
            LinearLayout pager = Ui.horizontal(host);
            Ui.addWeighted(pager, Ui.button(host, "Назад",
                    () -> showAudit(Math.max(0, host.auditPage - 1), host.auditQuery)), host);
            Ui.addWeighted(pager, Ui.text(host, "Страница " + (result.number + 1) + " из "
                    + Math.max(1, result.totalPages), 13), host);
            Ui.addWeighted(pager, Ui.button(host, "Далее",
                    () -> showAudit(host.auditPage + 1, host.auditQuery)), host);
            Ui.add(content, pager, host);
        });
    }
}
