package ru.mirea.kindergarten.android.ui;

import android.text.InputFilter;
import android.text.InputType;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.material.card.MaterialCardView;

import ru.mirea.kindergarten.android.model.Models;
import ru.mirea.kindergarten.android.security.SessionManager;
import ru.mirea.kindergarten.android.util.EnrollmentPresentation;

final class AuthScreens {
    private final MainActivity host;

    AuthScreens(MainActivity host) {
        this.host = host;
    }

    void showLogin(String message) {
        host.currentUser = null;
        LinearLayout content = host.page("Вход", null, true);
        MaterialCardView hero = Ui.card(host);
        hero.setCardBackgroundColor(0xff315f8c);
        LinearLayout welcome = Ui.vertical(host);
        welcome.setPadding(Ui.dp(host, 20), Ui.dp(host, 22), Ui.dp(host, 20), Ui.dp(host, 22));
        TextView brand = Ui.heading(host, "Место сад");
        brand.setTextColor(0xffffffff);
        brand.setTextSize(28);
        Ui.add(welcome, brand, host);
        TextView description = Ui.text(host, "Спокойное и понятное управление заявлениями", 15);
        description.setTextColor(0xffe3edf6);
        Ui.add(welcome, description, host);
        hero.addView(welcome);
        Ui.add(content, hero, host);

        MaterialCardView loginCard = Ui.card(host);
        LinearLayout form = Ui.vertical(host);
        form.setPadding(Ui.dp(host, 16), Ui.dp(host, 12), Ui.dp(host, 16), Ui.dp(host, 12));
        Ui.add(form, Ui.heading(host, "Войти в кабинет"), host);
        android.widget.EditText email = Ui.input(host, "Электронная почта",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        android.widget.EditText password = Ui.input(host, "Пароль",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        Ui.add(form, email, host);
        Ui.add(form, password, host);
        if (!EnrollmentPresentation.isBlank(message)) Ui.add(form, Ui.text(host, message, 14), host);
        Ui.gap(form, host, 8);
        Ui.add(form, Ui.button(host, "Войти", () -> {
            String address = email.getText().toString().trim();
            String secret = password.getText().toString();
            if (EnrollmentPresentation.isBlank(address) || EnrollmentPresentation.isBlank(secret)) {
                host.showError("Введите логин и пароль.");
                return;
            }
            host.execute(host.api.login(new Models.LoginRequest(address, secret)), tokens -> {
                try {
                    host.session.saveTokens(tokens.accessToken, tokens.refreshToken);
                    host.loadCurrentUser();
                } catch (SessionManager.SessionStorageException | IllegalStateException error) {
                    host.showError(error.getMessage());
                }
            });
        }), host);
        Ui.add(form, Ui.button(host, "Зарегистрироваться по email", host::showRegistration), host);
        loginCard.addView(form);
        Ui.add(content, loginCard, host);
    }

    void showRegistration() {
        LinearLayout content = host.page("Регистрация", () -> host.showLogin(null), true);
        Ui.add(content, Ui.text(host, "Создайте аккаунт с подтверждением электронной почты.", 14), host);

        MaterialCardView card = Ui.card(host);
        LinearLayout form = Ui.vertical(host);
        form.setPadding(Ui.dp(host, 16), Ui.dp(host, 12), Ui.dp(host, 16), Ui.dp(host, 12));
        android.widget.EditText name = Ui.input(host, "Имя");
        android.widget.EditText email = Ui.input(host, "Электронная почта",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        android.widget.EditText code = Ui.input(host, "Шестизначный код из письма", InputType.TYPE_CLASS_NUMBER);
        code.setFilters(new InputFilter[]{new InputFilter.LengthFilter(6)});
        android.widget.EditText password = Ui.input(host, "Пароль: 10+ символов, A-z и цифра",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        Ui.add(form, name, host);
        Ui.add(form, email, host);
        Ui.add(form, Ui.button(host, "Отправить код на почту", () -> {
            String address = email.getText().toString().trim();
            if (EnrollmentPresentation.isBlank(address)) {
                host.showError("Сначала укажите электронную почту.");
                return;
            }
            host.execute(host.api.requestRegistrationCode(new Models.RegistrationCodeRequest(address)), ignored ->
                    Toast.makeText(host, "Код отправлен. Проверьте почту.",
                            Toast.LENGTH_LONG).show());
        }), host);
        Ui.add(form, code, host);
        Ui.add(form, password, host);
        Ui.add(form, Ui.button(host, "Создать аккаунт", () -> {
            String address = email.getText().toString().trim();
            String fullName = name.getText().toString().trim();
            String verificationCode = code.getText().toString().trim();
            String secret = password.getText().toString();
            if (EnrollmentPresentation.isBlank(address)
                    || EnrollmentPresentation.isBlank(fullName)
                    || EnrollmentPresentation.isBlank(verificationCode)
                    || !EnrollmentPresentation.validPassword(secret)) {
                host.showError("Укажите почту, имя, код из письма и пароль от 10 символов с заглавной, строчной буквой и цифрой.");
                return;
            }
            host.execute(host.api.register(new Models.RegistrationRequest(
                    address, fullName, secret, verificationCode)), tokens -> {
                try {
                    host.session.saveTokens(tokens.accessToken, tokens.refreshToken);
                    host.loadCurrentUser();
                } catch (SessionManager.SessionStorageException | IllegalStateException error) {
                    host.showError(error.getMessage());
                }
            });
        }), host);
        card.addView(form);
        Ui.add(content, card, host);
    }

    void showPasswordChange(boolean required) {
        LinearLayout content = host.page(required ? "Смена временного пароля" : "Смена пароля",
                required ? null : host::showHome, true);
        Ui.add(content, Ui.text(host,
                "Пароль: минимум 10 символов, заглавная и строчная буквы, цифра.", 14), host);
        android.widget.EditText current = Ui.input(host, "Текущий пароль",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        android.widget.EditText next = Ui.input(host, "Новый пароль",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        android.widget.EditText confirmation = Ui.input(host, "Повторите новый пароль",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        Ui.add(content, current, host);
        Ui.add(content, next, host);
        Ui.add(content, confirmation, host);
        Ui.add(content, Ui.button(host, "Сохранить пароль", () -> {
            String oldPassword = current.getText().toString();
            String newPassword = next.getText().toString();
            if (!EnrollmentPresentation.validPassword(newPassword)) {
                next.setError("Пароль не соответствует требованиям.");
                return;
            }
            if (!newPassword.equals(confirmation.getText().toString())) {
                confirmation.setError("Пароли не совпадают.");
                return;
            }
            host.execute(host.api.changePassword(new Models.PasswordRequest(oldPassword, newPassword)), result -> {
                host.session.clear();
                host.currentUser = null;
                host.showLogin("Пароль изменён. Войдите с новым паролем.");
            });
        }), host);
    }
}
