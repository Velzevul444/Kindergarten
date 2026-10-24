package ui.parent;

import classes.Parents;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.GridPane;
import javafx.stage.Window;
import repositories.JdbcParentRepo;
import repositories.ParentRepo;
import services.ParentService;

import java.util.List;
import java.util.Optional;

public class ParentViewController {
    @FXML private TableView<Parents> parentTable;
    @FXML private TableColumn<Parents, Integer> parentIdColumn;
    @FXML private TableColumn<Parents, String> parentNameColumn;
    @FXML private TableColumn<Parents, String> parentEmailColumn;
    @FXML private TableColumn<Parents, String> parentPhoneColumn;
    @FXML private Label parentInfoLabel;

    private final ParentRepo parentRepository = new JdbcParentRepo();
    private final ParentService parentService = new ParentService(parentRepository);
    private final ObservableList<Parents> parents = FXCollections.observableArrayList();

    @FXML
    private void initialize() {
        parentIdColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
        parentNameColumn.setCellValueFactory(new PropertyValueFactory<>("name"));
        parentEmailColumn.setCellValueFactory(new PropertyValueFactory<>("email"));
        parentPhoneColumn.setCellValueFactory(new PropertyValueFactory<>("phone"));
        parentTable.setItems(parents);
    }

    public void onAuthenticated() {
        refreshParents();
    }

    @FXML
    private void onRefresh() {
        refreshParents();
    }

    @FXML
    private void onAdd() {
        showParentDialog(null).ifPresent(parent -> refreshParents());
    }

    @FXML
    private void onEdit() {
        Parents selected = parentTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showWarning("Выберите родителя для редактирования.");
            return;
        }
        showParentDialog(selected).ifPresent(parent -> refreshParents());
    }

    @FXML
    private void onDelete() {
        Parents selected = parentTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showWarning("Выберите родителя для удаления.");
            return;
        }

        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION);
        confirmation.setGraphic(null);
        confirmation.initOwner(ownerWindow());
        confirmation.setTitle("Подтверждение удаления");
        confirmation.setHeaderText("Удалить родителя «" + selected.getName() + "»?");
        confirmation.setContentText("Если к родителю привязаны заявления, удалить его нельзя.");
        ButtonType cancelButton = new ButtonType("Отменить", ButtonData.CANCEL_CLOSE);
        confirmation.getButtonTypes().setAll(ButtonType.OK, cancelButton);
        if (confirmation.showAndWait().orElse(cancelButton) != ButtonType.OK) {
            return;
        }

        try {
            parentService.delete(selected.getId());
            refreshParents();
        } catch (RuntimeException error) {
            showError("Не удалось удалить родителя", error.getMessage());
        }
    }

    private Optional<Parents> showParentDialog(Parents existing) {
        Dialog<Parents> dialog = new Dialog<>();
        dialog.initOwner(ownerWindow());
        dialog.setTitle(existing == null ? "Новый родитель" : "Редактирование родителя");
        dialog.setHeaderText(existing == null ? "Введите данные родителя" : "Измените данные родителя");
        ButtonType saveButton = new ButtonType("Сохранить", ButtonData.OK_DONE);
        ButtonType cancelButton = new ButtonType("Отменить", ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(saveButton, cancelButton);

        TextField nameField = new TextField(existing == null ? "" : existing.getName());
        nameField.setPromptText("Имя и фамилия");
        TextField emailField = new TextField(existing == null ? "" : existing.getEmail());
        emailField.setPromptText("Электронная почта");
        TextField phoneField = new TextField();
        phoneField.setTextFormatter(new TextFormatter<String>(change -> {
            String text = change.getControlNewText();
            String digits = text.replaceAll("\\D", "");
            if (digits.length() > 11) {
                digits = digits.substring(0, 11);
            }
            String formatted = digits.isEmpty() ? "" : "+" + digits;
            if (!formatted.equals(text)) {
                change.setRange(0, change.getControlText().length());
                change.setText(formatted);
                change.setCaretPosition(formatted.length());
                change.setAnchor(formatted.length());
            }
            return change;
        }));
        phoneField.setText(existing == null ? "" : existing.getPhone());
        phoneField.setPromptText("Телефон");

        GridPane form = new GridPane();
        form.setHgap(12);
        form.setVgap(12);
        form.addRow(0, new Label("Имя:"), nameField);
        form.addRow(1, new Label("Электронная почта:"), emailField);
        form.addRow(2, new Label("Телефон:"), phoneField);
        dialog.getDialogPane().setContent(form);

        Parents[] savedParent = new Parents[1];
        dialog.getDialogPane().lookupButton(saveButton).addEventFilter(ActionEvent.ACTION, event -> {
            Window dialogWindow = dialog.getDialogPane().getScene().getWindow();
            if (nameField.getText() == null || nameField.getText().isBlank()) {
                showWarning("Укажите имя родителя.", dialogWindow);
                event.consume();
            } else if (emailField.getText() == null || emailField.getText().isBlank()) {
                showWarning("Укажите адрес электронной почты.", dialogWindow);
                event.consume();
            } else if (phoneField.getText() == null || phoneField.getText().isBlank()) {
                showWarning("Укажите телефон.", dialogWindow);
                event.consume();
            } else if (!phoneField.getText().matches("\\+\\d{11}")) {
                showWarning("Телефон должен содержать ровно 11 цифр после знака +.", dialogWindow);
                event.consume();
            } else {
                try {
                    Parents parent = new Parents(
                            nameField.getText().trim(),
                            existing == null ? nextParentId() : existing.getId(),
                            emailField.getText().trim(),
                            phoneField.getText().trim()
                    );
                    if (existing == null) {
                        parentService.create(parent);
                    } else {
                        parentService.update(parent);
                    }
                    savedParent[0] = parent;
                } catch (RuntimeException error) {
                    showError(
                            existing == null ? "Не удалось добавить родителя" : "Не удалось сохранить изменения",
                            error.getMessage(),
                            dialogWindow
                    );
                    event.consume();
                }
            }
        });
        dialog.setResultConverter(button -> button == saveButton ? savedParent[0] : null);
        return dialog.showAndWait();
    }

    private int nextParentId() {
        int maxId = parents.stream().mapToInt(Parents::getId).max().orElse(0);
        if (maxId == Integer.MAX_VALUE) {
            throw new IllegalStateException("Невозможно создать ID родителя: достигнут предел числового диапазона.");
        }
        return maxId + 1;
    }

    private void refreshParents() {
        try {
            List<Parents> loadedParents = parentService.findAll();
            parents.setAll(loadedParents);
            parentInfoLabel.setText("Всего родителей: " + parents.size());
        } catch (RuntimeException error) {
            showError("Не удалось загрузить список родителей", error.getMessage());
        }
    }

    private Window ownerWindow() {
        return parentTable.getScene() == null ? null : parentTable.getScene().getWindow();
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

    private void showError(String title, String message) {
        showError(title, message, ownerWindow());
    }

    private void showError(String title, String message, Window owner) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setGraphic(null);
        alert.initOwner(owner);
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.setContentText(message == null ? "Произошла непредвиденная ошибка." : message);
        alert.showAndWait();
    }
}
