package ui.auth;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.layout.GridPane;
import javafx.stage.Window;
import services.AuthService;

public class AuthController {
    @FXML private Label authStatusLabel;
    @FXML private Button loginButton;
    @FXML private Button registerButton;
    @FXML private Button logoutButton;

    private final AuthService authService = new AuthService();
    private Runnable onAuthenticated;
    private Runnable onLoggedOut;

    @FXML
    private void initialize() {
        setAuthenticated(false);
    }

    public void setOnAuthenticated(Runnable onAuthenticated) {
        this.onAuthenticated = onAuthenticated;
    }

    public void setOnLoggedOut(Runnable onLoggedOut) {
        this.onLoggedOut = onLoggedOut;
    }

    @FXML
    private void onLogout() {
        setAuthenticated(false);
        authStatusLabel.setText("Вы вышли из аккаунта.");
        if (onLoggedOut != null) {
            onLoggedOut.run();
        }
    }

    @FXML
    private void onLogin() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(ownerWindow());
        dialog.setTitle("Вход");
        dialog.setHeaderText("Введите почту и пароль");

        ButtonType loginButton = new ButtonType("Войти", ButtonData.OK_DONE);
        ButtonType cancelButton = new ButtonType("Отменить", ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(loginButton, cancelButton);

        TextField emailField = new TextField();
        emailField.setPromptText("Электронная почта");
        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Пароль");

        GridPane form = new GridPane();
        form.setHgap(10);
        form.setVgap(10);
        form.addRow(0, new Label("Почта:"), emailField);
        form.addRow(1, new Label("Пароль:"), passwordField);
        dialog.getDialogPane().setContent(form);

        dialog.getDialogPane().lookupButton(loginButton)
                .addEventFilter(ActionEvent.ACTION, event -> {
                    try {
                        authService.login(emailField.getText(), passwordField.getText());
                    } catch (RuntimeException error) {
                        event.consume();
                        showError("Не удалось войти", error, dialog.getDialogPane().getScene().getWindow());
                    }
                });

        dialog.showAndWait()
                .filter(button -> button == loginButton)
                .ifPresent(button -> completeAuthentication("Вход выполнен"));
    }

    @FXML
    private void onRegister() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(ownerWindow());
        dialog.setTitle("Регистрация");
        dialog.setHeaderText("Создайте учётную запись");

        ButtonType sendCodeButton = new ButtonType("Получить код", ButtonData.OTHER);
        ButtonType registerButton = new ButtonType("Зарегистрироваться", ButtonData.OK_DONE);
        ButtonType cancelButton = new ButtonType("Отменить", ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(sendCodeButton, registerButton, cancelButton);

        TextField emailField = new TextField();
        emailField.setPromptText("Электронная почта");
        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Пароль");
        TextField codeField = new TextField();
        codeField.setPromptText("Код из письма");

        GridPane form = new GridPane();
        form.setHgap(10);
        form.setVgap(10);
        form.addRow(0, new Label("Почта:"), emailField);
        form.addRow(1, new Label("Пароль:"), passwordField);
        form.addRow(2, new Label("Код:"), codeField);
        dialog.getDialogPane().setContent(form);

        dialog.getDialogPane().lookupButton(sendCodeButton)
                .addEventFilter(ActionEvent.ACTION, event -> {
                    event.consume();
                    try {
                        if (passwordField.getText().isBlank()) {
                            throw new IllegalArgumentException("Введи пароль.");
                        }
                        authService.requestRegistrationCode(emailField.getText());
                        showInformation("Код отправлен", "Проверь почту и введи код в это окно.");
                    } catch (RuntimeException error) {
                        showError(
                                "Не удалось отправить код",
                                error,
                                dialog.getDialogPane().getScene().getWindow()
                        );
                    }
                });

        dialog.getDialogPane().lookupButton(registerButton)
                .addEventFilter(ActionEvent.ACTION, event -> {
                    try {
                        authService.register(emailField.getText(), passwordField.getText(), codeField.getText());
                    } catch (RuntimeException error) {
                        event.consume();
                        showError(
                                "Не удалось зарегистрироваться",
                                error,
                                dialog.getDialogPane().getScene().getWindow()
                        );
                    }
                });

        dialog.showAndWait()
                .filter(button -> button == registerButton)
                .ifPresent(button -> completeAuthentication("Регистрация завершена"));
    }

    private void completeAuthentication(String message) {
        setAuthenticated(true);
        authStatusLabel.setText(message + ". Доступ к системе открыт.");
        showInformation(message, "Доступ к рабочим разделам открыт.");
        if (onAuthenticated != null) {
            onAuthenticated.run();
        }
    }

    private void setAuthenticated(boolean authenticated) {
        loginButton.setVisible(!authenticated);
        loginButton.setManaged(!authenticated);
        registerButton.setVisible(!authenticated);
        registerButton.setManaged(!authenticated);
        logoutButton.setVisible(authenticated);
        logoutButton.setManaged(authenticated);
    }

    private Window ownerWindow() {
        return authStatusLabel.getScene() == null ? null : authStatusLabel.getScene().getWindow();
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

    private void showError(String title, Exception error, Window owner) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setGraphic(null);
        alert.initOwner(owner);
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.setContentText(error.getMessage() == null
                ? "Произошла непредвиденная ошибка."
                : error.getMessage());
        alert.showAndWait();
    }
}
