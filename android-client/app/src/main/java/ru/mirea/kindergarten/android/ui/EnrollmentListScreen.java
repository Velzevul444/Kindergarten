package ru.mirea.kindergarten.android.ui;

import android.text.InputType;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;

import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import ru.mirea.kindergarten.android.model.Models;

final class EnrollmentListScreen {
    private final MainActivity host;

    EnrollmentListScreen(MainActivity host) {
        this.host = host;
    }

    void showItems(int pageNumber) {
        host.itemPage = Math.max(0, pageNumber);
        LinearLayout content = host.page("Заявления", host::showHome, false);
        host.itemSearch = Ui.input(host, "Поиск: ФИО ребёнка, родителя или код");
        Ui.add(content, host.itemSearch, host);
        host.itemStatus = Ui.spinner(host, new String[]{"Любой статус", "Новая", "На рассмотрении", "Одобрена", "Отклонена", "Зачислена"});
        host.itemArchive = Ui.spinner(host, new String[]{"Активные", "Архив", "Все"});
        host.itemMedical = Ui.spinner(host, new String[]{"Любая мед. отметка", "Есть отметка", "Нет отметки"});
        host.itemGroup = Ui.spinner(host, new String[]{"Все группы"});
        host.itemPriorityLevel = Ui.spinner(host, new String[]{"Любой приоритет", "Низкий", "Средний", "Высокий"});
        host.itemSort = Ui.spinner(host, new String[]{"Дата создания", "Дата изменения", "Код", "ФИО ребёнка", "Приоритет", "Статус"});
        host.itemDirection = Ui.spinner(host, new String[]{"Сначала новые / по убыванию", "По возрастанию"});
        host.itemMinPriority = Ui.input(host, "Приоритет от", InputType.TYPE_CLASS_NUMBER);
        host.itemMaxPriority = Ui.input(host, "Приоритет до", InputType.TYPE_CLASS_NUMBER);
        host.itemTag = Ui.input(host, "Тег");

        LinearLayout primaryControls = Ui.horizontal(host);
        Ui.addWeighted(primaryControls, Ui.button(host, "Найти", () -> {
            host.itemPage = 0;
            loadItems();
        }), host);
        Ui.addWeighted(primaryControls, Ui.button(host, "Фильтры", this::showFilterDialog), host);
        if (host.canEdit()) {
            Ui.addWeighted(primaryControls, Ui.button(host, "Создать",
                    () -> host.showEnrollmentForm(null)), host);
        }
        Ui.add(content, primaryControls, host);

        LinearLayout fileControls = Ui.horizontal(host);
        Ui.addWeighted(fileControls, Ui.button(host, "Импорт CSV", () ->
                host.openCsvLauncher.launch(new String[]{"text/*", "application/csv", "application/vnd.ms-excel"})), host);
        Ui.addWeighted(fileControls, Ui.button(host, "Экспорт CSV", host::exportCsv), host);
        Ui.add(content, fileControls, host);

        LinearLayout bulk = Ui.horizontal(host);
        host.selectedCount = Ui.text(host, "Выбрано: 0", 14);
        Ui.addWeighted(bulk, host.selectedCount, host);
        if (host.canEdit()) {
            Ui.addWeighted(bulk, Ui.button(host, "Массовое действие", this::chooseBulkAction), host);
        }
        Ui.add(content, bulk, host);

        host.itemPageLabel = Ui.text(host, "Страница …", 14);
        LinearLayout pager = Ui.horizontal(host);
        Ui.addWeighted(pager, Ui.button(host, "Назад", () -> {
            host.itemPage = Math.max(0, host.itemPage - 1);
            loadItems();
        }), host);
        Ui.addWeighted(pager, host.itemPageLabel, host);
        Ui.addWeighted(pager, Ui.button(host, "Далее", () -> {
            host.itemPage++;
            loadItems();
        }), host);
        Ui.add(content, pager, host);

        host.itemRefresh = new SwipeRefreshLayout(host);
        RecyclerView recycler = new RecyclerView(host);
        recycler.setLayoutManager(new LinearLayoutManager(host));
        host.enrollmentAdapter = new EnrollmentAdapter(new EnrollmentAdapter.Listener() {
            @Override
            public void open(Models.Enrollment item) {
                host.showEnrollment(item.id);
            }

            @Override
            public void selectionChanged(Set<String> selected) {
                if (host.selectedCount != null) {
                    host.selectedCount.setText("Выбрано: " + selected.size());
                }
            }
        }, host.selectedItemIds);
        recycler.setAdapter(host.enrollmentAdapter);
        host.itemRefresh.setOnRefreshListener(this::loadItems);
        host.itemRefresh.addView(recycler);
        content.addView(host.itemRefresh, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        host.execute(host.api.references(true), groups -> {
            host.filterGroups = groups == null ? new ArrayList<>() : groups;
            List<String> choices = new ArrayList<>();
            choices.add("Все группы");
            for (Models.Group group : host.filterGroups) {
                choices.add(group.name + (group.active ? "" : " (отключена)"));
            }
            host.itemGroup.setAdapter(new ArrayAdapter<>(host,
                    android.R.layout.simple_spinner_item, choices));
        });
        loadItems();
    }

    private void showFilterDialog() {
        LinearLayout filters = Ui.vertical(host);
        Ui.add(filters, Ui.text(host, "Статус", 13), host);
        Ui.add(filters, host.itemStatus, host);
        Ui.add(filters, Ui.text(host, "Состояние записи", 13), host);
        Ui.add(filters, host.itemArchive, host);
        Ui.add(filters, Ui.text(host, "Логический признак", 13), host);
        Ui.add(filters, host.itemMedical, host);
        Ui.add(filters, Ui.text(host, "Справочная группа", 13), host);
        Ui.add(filters, host.itemGroup, host);
        Ui.add(filters, Ui.text(host, "Вычисляемый показатель", 13), host);
        Ui.add(filters, host.itemPriorityLevel, host);
        LinearLayout priorityRange = Ui.horizontal(host);
        Ui.addWeighted(priorityRange, host.itemMinPriority, host);
        Ui.addWeighted(priorityRange, host.itemMaxPriority, host);
        Ui.add(filters, priorityRange, host);
        Ui.add(filters, host.itemTag, host);
        Ui.add(filters, Ui.text(host, "Сортировка", 13), host);
        LinearLayout sorting = Ui.horizontal(host);
        Ui.addWeighted(sorting, host.itemSort, host);
        Ui.addWeighted(sorting, host.itemDirection, host);
        Ui.add(filters, sorting, host);
        ScrollView scroll = new ScrollView(host);
        scroll.addView(filters);
        AlertDialog dialog = new AlertDialog.Builder(host).setTitle("Фильтры и сортировка")
                .setView(scroll)
                .setNegativeButton("Отмена", null)
                .setNeutralButton("Сбросить", (ignoredDialog, which) -> {
                    host.itemStatus.setSelection(0);
                    host.itemArchive.setSelection(0);
                    host.itemMedical.setSelection(0);
                    host.itemGroup.setSelection(0);
                    host.itemPriorityLevel.setSelection(0);
                    host.itemSort.setSelection(0);
                    host.itemDirection.setSelection(0);
                    host.itemMinPriority.setText("");
                    host.itemMaxPriority.setText("");
                    host.itemTag.setText("");
                    host.itemPage = 0;
                    loadItems();
                })
                .setPositiveButton("Применить", (ignoredDialog, which) -> {
                    host.itemPage = 0;
                    loadItems();
                }).create();
        dialog.setOnDismissListener(ignored -> filters.removeAllViews());
        dialog.show();
    }

    private void loadItems() {
        if (host.enrollmentAdapter == null) return;
        Map<String, String> filters;
        try {
            filters = itemFilters();
        } catch (IllegalArgumentException error) {
            host.showError(error.getMessage());
            return;
        }
        filters.put("page", Integer.toString(host.itemPage));
        filters.put("size", "20");
        String[] sortFields = {"createdAt", "updatedAt", "externalCode", "childFullName", "priorityScore", "status"};
        filters.put("sortBy", sortFields[Math.min(host.itemSort.getSelectedItemPosition(), sortFields.length - 1)]);
        filters.put("direction", host.itemDirection.getSelectedItemPosition() == 1 ? "asc" : "desc");
        if (host.itemRefresh != null) host.itemRefresh.setRefreshing(true);
        host.execute(host.api.items(filters), result -> {
            if (host.itemRefresh != null) host.itemRefresh.setRefreshing(false);
            if (result == null) {
                host.showError("Сервер вернул пустой список.");
                return;
            }
            if (result.totalPages > 0 && host.itemPage >= result.totalPages) {
                host.itemPage = result.totalPages - 1;
                loadItems();
                return;
            }
            host.enrollmentAdapter.submit(result.content);
            host.itemPageLabel.setText("Страница " + (result.number + 1) + " из "
                    + Math.max(1, result.totalPages) + " · всего " + result.totalElements);
        }, error -> {
            if (host.itemRefresh != null) host.itemRefresh.setRefreshing(false);
            host.showError(error);
        });
    }

    Map<String, String> itemFilters() {
        Map<String, String> filters = new HashMap<>();
        host.put(filters, "q", host.itemSearch.getText().toString().trim());
        int status = host.itemStatus.getSelectedItemPosition();
        if (status > 0) filters.put("status", MainActivity.STATUSES[status - 1]);
        int archived = host.itemArchive.getSelectedItemPosition();
        if (archived != 2) filters.put("archived", archived == 1 ? "true" : "false");
        int medical = host.itemMedical.getSelectedItemPosition();
        if (medical > 0) filters.put("hasMedicalNote", medical == 1 ? "true" : "false");
        int group = host.itemGroup.getSelectedItemPosition();
        if (group > 0 && group <= host.filterGroups.size()) {
            filters.put("groupId", host.filterGroups.get(group - 1).id);
        }
        int priority = host.itemPriorityLevel.getSelectedItemPosition();
        if (priority > 0) filters.put("priorityLevel", new String[]{"", "LOW", "MEDIUM", "HIGH"}[priority]);
        int min = parseOptionalInteger(host.itemMinPriority, "Минимальный приоритет");
        int max = parseOptionalInteger(host.itemMaxPriority, "Максимальный приоритет");
        if (min >= 0) filters.put("minPriority", Integer.toString(min));
        if (max >= 0) filters.put("maxPriority", Integer.toString(max));
        host.put(filters, "tag", host.itemTag.getText().toString().trim());
        return filters;
    }

    private int parseOptionalInteger(EditText input, String title) {
        String value = input.getText().toString().trim();
        if (value.isEmpty()) return -1;
        try {
            int parsed = Integer.parseInt(value);
            if (parsed < 0 || parsed > 100) throw new NumberFormatException();
            return parsed;
        } catch (NumberFormatException error) {
            input.setError(title + ": введите число от 0 до 100");
            throw new IllegalArgumentException(title + ": введите число от 0 до 100");
        }
    }

    private void chooseBulkAction() {
        Set<String> selected = host.enrollmentAdapter == null
                ? new HashSet<>() : host.enrollmentAdapter.selectedIds();
        if (selected.isEmpty()) {
            host.showError("Сначала выберите заявления.");
            return;
        }
        List<String> actions = new ArrayList<>(Arrays.asList(
                "Архивировать", "Восстановить", "Изменить статус", "Добавить тег", "Удалить тег"));
        new AlertDialog.Builder(host).setTitle("Массовая операция")
                .setItems(actions.toArray(new String[0]), (dialog, index) -> {
                    String[] codes = {"archive", "restore", "status", "add-tag", "remove-tag"};
                    if (index == 2) {
                        new AlertDialog.Builder(host).setTitle("Новый статус")
                                .setItems(new String[]{"NEW", "REVIEW", "APPROVED", "REJECTED", "ENROLLED"},
                                        (statusDialog, statusIndex) -> executeBulk(selected, codes[index],
                                                MainActivity.STATUSES[statusIndex], null))
                                .show();
                    } else if (index >= 3) {
                        EditText tag = Ui.input(host, "Название тега");
                        new AlertDialog.Builder(host).setTitle("Массовое изменение тега")
                                .setView(tag)
                                .setNegativeButton("Отмена", null)
                                .setPositiveButton("Выполнить", (tagDialog, ignored) ->
                                        executeBulk(selected, codes[index], null, tag.getText().toString().trim()))
                                .show();
                    } else {
                        executeBulk(selected, codes[index], null, null);
                    }
                }).setNegativeButton("Отмена", null).show();
    }

    private void executeBulk(Set<String> ids, String action, String status, String tag) {
        host.execute(host.api.bulk(new Models.BulkRequest(new ArrayList<>(ids), action, status, tag)), result -> {
            StringBuilder message = new StringBuilder("Успешно: ")
                    .append(result == null || result.succeeded == null ? 0 : result.succeeded.size())
                    .append(" · ошибок: ")
                    .append(result == null || result.failed == null ? 0 : result.failed.size());
            if (result != null && result.failed != null) {
                for (Models.BulkFailure failure : result.failed) {
                    message.append("\n").append(failure.id).append(": ").append(failure.message);
                }
            }
            new AlertDialog.Builder(host).setTitle("Результат операции")
                    .setMessage(message.toString()).setPositiveButton("OK", null).show();
            if (host.enrollmentAdapter != null) host.enrollmentAdapter.clearSelection();
            loadItems();
        });
    }
}
