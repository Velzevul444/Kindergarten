package ui.enrollment;

import Enumes.Status;
import classes.Enrollment;
import classes.Parents;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.GridPane;
import javafx.stage.FileChooser;
import javafx.stage.Window;
import javafx.util.StringConverter;
import repositories.EnrollmentRepo;
import repositories.JdbcEnrollRepo;
import repositories.JdbcParentRepo;
import repositories.ParentRepo;
import services.EnrollService;
import utils.ExcelExporter;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public class EnrollmentController {
    @FXML private TextField searchField;
    @FXML private ComboBox<Status> statusFilter;
    @FXML private DatePicker dateFromFilter;
    @FXML private DatePicker dateToFilter;
    @FXML private TableView<Enrollment> enrollmentTable;
    @FXML private TableColumn<Enrollment, String> childNameColumn;
    @FXML private TableColumn<Enrollment, Integer> parentIdColumn;
    @FXML private TableColumn<Enrollment, LocalDate> createdAtColumn;
    @FXML private TableColumn<Enrollment, Status> statusColumn;
    @FXML private Label infoLabel;
    private final EnrollmentRepo enrollmentRepository = new JdbcEnrollRepo();
    private final ParentRepo parentRepository = new JdbcParentRepo();
    private final EnrollService enrollmentService =
            new EnrollService(enrollmentRepository, parentRepository);
    private final ObservableList<Enrollment> enrollments = FXCollections.observableArrayList();
    private FilteredList<Enrollment> filteredEnrollments;
    @FXML
    private void initialize() {
        childNameColumn.setCellValueFactory(new PropertyValueFactory<>("childName"));
        parentIdColumn.setCellValueFactory(new PropertyValueFactory<>("parentId"));
        createdAtColumn.setCellValueFactory(new PropertyValueFactory<>("createdAt"));
        statusColumn.setCellValueFactory(new PropertyValueFactory<>("status"));

        statusFilter.getItems().add(null);
        statusFilter.getItems().addAll(Status.values());
        statusFilter.setConverter(new StringConverter<>() {
            @Override
            public String toString(Status status) {
                return status == null ? "Все статусы" : status.name();
            }

            @Override
            public Status fromString(String value) {
                return value == null || value.equals("Все статусы") ? null : Status.valueOf(value);
            }
        });
        statusFilter.getSelectionModel().selectFirst();
        filteredEnrollments = new FilteredList<>(enrollments);
        enrollmentTable.setItems(filteredEnrollments);

        searchField.textProperty().addListener((observable, oldValue, newValue) -> applyFilters());
        statusFilter.valueProperty().addListener((observable, oldValue, newValue) -> applyFilters());
        dateFromFilter.valueProperty().addListener((observable, oldValue, newValue) -> applyFilters());
        dateToFilter.valueProperty().addListener((observable, oldValue, newValue) -> applyFilters());
    }

    @FXML
    private void onRefresh() {
        refreshData(true);
    }

    @FXML
    private void onAdd() {
        showEnrollmentDialog(null).ifPresent(enrollment -> refreshData(false));
    }

    @FXML
    private void onEdit() {
        Enrollment selected = enrollmentTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showWarning("Выберите заявление для редактирования.");
            return;
        }

        showEnrollmentDialog(selected).ifPresent(updated -> refreshData(false));
    }

    @FXML
    private void onDelete() {
        Enrollment selected = enrollmentTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showWarning("Выберите заявление для удаления.");
            return;
        }

        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION);
        confirmation.setGraphic(null);
        confirmation.setTitle("Подтверждение удаления");
        confirmation.setHeaderText("Удалить заявление №" + selected.getId() + "?");
        confirmation.setContentText("Заявление на ребёнка «" + selected.getChildName() + "» будет удалено.");
        ButtonType cancelButton = new ButtonType("Отменить", ButtonData.CANCEL_CLOSE);
        confirmation.getButtonTypes().setAll(ButtonType.OK, cancelButton);
        if (confirmation.showAndWait().orElse(cancelButton) != ButtonType.OK) {
            return;
        }

        try {
            enrollmentService.delete(selected.getId());
            refreshData(false);
        } catch (RuntimeException error) {
            showError("Не удалось удалить заявление", error);
        }
    }

    @FXML
    private void onExport() {
        if (filteredEnrollments.isEmpty()) {
            showWarning("Нет заявлений для экспорта.");
            return;
        }

        FileChooser chooser = new FileChooser();
        chooser.setTitle("Экспорт заявлений");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Книга Excel (*.xlsx)", "*.xlsx")
        );
        chooser.setInitialFileName("заявления.xlsx");
        File file = chooser.showSaveDialog(ownerWindow());
        if (file == null) {
            return;
        }
        if (!file.getName().toLowerCase().endsWith(".xlsx")) {
            file = new File(file.getParentFile(), file.getName() + ".xlsx");
        }

        try {
            ExcelExporter.exportEnrollments(new ArrayList<>(filteredEnrollments), file);
            showInformation("Экспорт завершён", "Файл сохранён:\n" + file.getAbsolutePath());
        } catch (IOException error) {
            showError("Не удалось экспортировать заявления",
                    "Не удалось сохранить файл. Проверьте, что у вас есть права на запись в выбранную папку.");
        } catch (RuntimeException error) {
            showError("Не удалось экспортировать заявления",
                    "Не удалось создать Excel-файл. Проверьте выбранный путь и доступность папки.");
        }
    }

    @FXML
    private void onStatistics() {
        try {
            List<Enrollment> all = enrollmentService.findAll();
            long total = all.size();
            long newCount = countByStatus(all, Status.New);
            long reviewCount = countByStatus(all, Status.Review);
            long approvedCount = countByStatus(all, Status.Approved);
            long enrolledCount = countByStatus(all, Status.Enrolled);
            long parentCount = parentRepository.findAll().size();
            String oldestDate = all.stream()
                    .map(Enrollment::getCreatedAt)
                    .min(Comparator.naturalOrder())
                    .map(LocalDate::toString)
                    .orElse("—");
            String latestDate = all.stream()
                    .map(Enrollment::getCreatedAt)
                    .max(Comparator.naturalOrder())
                    .map(LocalDate::toString)
                    .orElse("—");

            String text = "Всего заявлений: " + total
                    + "\nВсего родителей: " + parentCount
                    + "\nНовые: " + newCount
                    + "\nНа рассмотрении: " + reviewCount
                    + "\nОдобрено: " + approvedCount
                    + "\nЗачислено: " + enrolledCount
                    + "\nСамая ранняя дата заявления: " + oldestDate
                    + "\nСамая поздняя дата заявления: " + latestDate;
            showInformation("Статистика заявлений", text);
        } catch (RuntimeException error) {
            showError("Не удалось загрузить статистику", error);
        }
    }

    public void onAuthenticated() {
        refreshData(false);
    }

    private Optional<Enrollment> showEnrollmentDialog(Enrollment existing) {
        List<Parents> parents;
        try {
            parents = parentRepository.findAll();
        } catch (RuntimeException error) {
            showError("Не удалось загрузить список родителей", error);
            return Optional.empty();
        }
        if (parents.isEmpty()) {
            showWarning("В базе данных нет родителей. Сначала добавьте родителя.");
            return Optional.empty();
        }

        Dialog<Enrollment> dialog = new Dialog<>();
        dialog.initOwner(ownerWindow());
        dialog.setTitle(existing == null ? "Новое заявление" : "Редактирование заявления");
        dialog.setHeaderText(existing == null ? "Введите данные заявления" : "Измените данные заявления");
        ButtonType saveButton = new ButtonType("Сохранить", ButtonData.OK_DONE);
        ButtonType cancelButton = new ButtonType("Отменить", ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(saveButton, cancelButton);

        TextField childName = new TextField(existing == null ? "" : existing.getChildName());
        childName.setPromptText("Имя ребёнка");
        ComboBox<Parents> parentChoice = new ComboBox<>(FXCollections.observableArrayList(parents));
        parentChoice.setMaxWidth(Double.MAX_VALUE);
        parentChoice.setConverter(new StringConverter<>() {
            @Override
            public String toString(Parents parent) {
                return parent == null ? "" : parent.getName() + " (ID " + parent.getId() + ")";
            }

            @Override
            public Parents fromString(String value) {
                return null;
            }
        });
        ComboBox<Status> statusChoice = new ComboBox<>(FXCollections.observableArrayList(Status.values()));
        DatePicker createdAt = new DatePicker(existing == null ? LocalDate.now() : existing.getCreatedAt());
        createdAt.setMaxWidth(Double.MAX_VALUE);
        if (existing == null) {
            parentChoice.getSelectionModel().selectFirst();
            statusChoice.setValue(Status.New);
        } else {
            parents.stream()
                    .filter(parent -> parent.getId() == existing.getParentId())
                    .findFirst()
                    .ifPresent(parentChoice::setValue);
            statusChoice.setValue(existing.getStatus());
        }

        GridPane form = new GridPane();
        form.setHgap(12);
        form.setVgap(12);
        form.addRow(0, new Label("Имя ребёнка:"), childName);
        form.addRow(1, new Label("Родитель:"), parentChoice);
        form.addRow(2, new Label("Дата заявления:"), createdAt);
        form.addRow(3, new Label("Статус:"), statusChoice);
        dialog.getDialogPane().setContent(form);

        Enrollment[] savedEnrollment = new Enrollment[1];
        dialog.getDialogPane().lookupButton(saveButton).addEventFilter(ActionEvent.ACTION, event -> {
            Window dialogWindow = dialog.getDialogPane().getScene().getWindow();
            if (childName.getText() == null || childName.getText().isBlank()) {
                showWarning("Заполните имя ребёнка.", dialogWindow);
                event.consume();
            } else if (parentChoice.getValue() == null) {
                showWarning("Выберите родителя.", dialogWindow);
                event.consume();
            } else if (createdAt.getValue() == null || statusChoice.getValue() == null) {
                showWarning("Укажите дату заявления и статус.", dialogWindow);
                event.consume();
            } else {
                try {
                    int id = existing == null ? nextEnrollmentId() : existing.getId();
                    Enrollment enrollment = new Enrollment(
                            id,
                            childName.getText().trim(),
                            parentChoice.getValue().getId(),
                            createdAt.getValue(),
                            statusChoice.getValue()
                    );
                    if (existing == null) {
                        enrollmentService.create(enrollment);
                    } else {
                        enrollmentService.update(enrollment);
                    }
                    savedEnrollment[0] = enrollment;
                } catch (RuntimeException error) {
                    showError(
                            existing == null ? "Не удалось добавить заявление" : "Не удалось сохранить изменения",
                            error,
                            dialogWindow
                    );
                    event.consume();
                }
            }
        });
        dialog.setResultConverter(button -> button == saveButton ? savedEnrollment[0] : null);
        return dialog.showAndWait();
    }

    private int nextEnrollmentId() {
        int maxId = enrollments.stream()
                .mapToInt(Enrollment::getId)
                .max()
                .orElse(0);
        if (maxId == Integer.MAX_VALUE) {
            throw new IllegalStateException("Невозможно создать ID заявления: достигнут предел числового диапазона.");
        }
        return maxId + 1;
    }

    private void refreshData(boolean showSuccess) {
        try {
            enrollments.setAll(enrollmentService.findAll());
            applyFilters();
            if (showSuccess) {
                infoLabel.setText("Показано заявлений: " + filteredEnrollments.size()
                        + " из " + enrollments.size() + " — данные обновлены");
            }
        } catch (RuntimeException error) {
            showError("Не удалось загрузить заявления из базы данных", error);
        }
    }

    private void applyFilters() {
        if (filteredEnrollments == null) {
            return;
        }
        String query = searchField.getText() == null
                ? ""
                : searchField.getText().trim().toLowerCase();
        Status selectedStatus = statusFilter.getValue();
        LocalDate from = dateFromFilter.getValue();
        LocalDate to = dateToFilter.getValue();

        filteredEnrollments.setPredicate(enrollment -> {
            if (selectedStatus != null && enrollment.getStatus() != selectedStatus) {
                return false;
            }
            if (from != null && enrollment.getCreatedAt().isBefore(from)) {
                return false;
            }
            if (to != null && enrollment.getCreatedAt().isAfter(to)) {
                return false;
            }
            if (query.isEmpty()) {
                return true;
            }
            if (query.matches("\\d+")) {
                return String.valueOf(enrollment.getParentId()).equals(query);
            }
            return enrollment.getChildName().toLowerCase().contains(query)
                    || enrollment.getCreatedAt().toString().contains(query)
                    || enrollment.getStatus().name().toLowerCase().contains(query);
        });
        infoLabel.setText("Показано заявлений: " + filteredEnrollments.size()
                + " из " + enrollments.size());
    }

    private long countByStatus(List<Enrollment> all, Status status) {
        return all.stream().filter(enrollment -> enrollment.getStatus() == status).count();
    }

    private Window ownerWindow() {
        return enrollmentTable.getScene() == null ? null : enrollmentTable.getScene().getWindow();
    }

    private void showWarning(String message) {
        showWarning(message, ownerWindow());
    }

    private void showWarning(String message, Window owner) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setGraphic(null);
        alert.initOwner(owner);
        alert.setTitle("Проверьте данные");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private void showInformation(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setGraphic(null);
        alert.initOwner(ownerWindow());
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private void showError(String title, Exception error) {
        showError(title, error, ownerWindow());
    }

    private void showError(String title, Exception error, Window owner) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setGraphic(null);
        alert.initOwner(owner);
        alert.setTitle(title);
        alert.setHeaderText(title);
        String detail = error.getMessage() == null
                ? "Произошла непредвиденная ошибка."
                : error.getMessage();
        alert.setContentText(detail);
        alert.showAndWait();
    }

    private void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setGraphic(null);
        alert.initOwner(ownerWindow());
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
