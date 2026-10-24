package services;

import repositories.UserRepository;

import java.util.Locale;
import java.util.Optional;

public class AuthService {
    private final UserRepository userRepository = new UserRepository();
    private final EmailService emailService = new EmailService();

    public void requestRegistrationCode(String email) {
        String normalizedEmail = normalizeEmail(email);

        if (userRepository.findPasswordByEmail(normalizedEmail).isPresent()) {
            throw new IllegalArgumentException(
                    "Пользователь с такой почтой уже зарегистрирован."
            );
        }

        emailService.requestCode(normalizedEmail);
    }

    public void register(String email, String password, String code) {
        String normalizedEmail = normalizeEmail(email);

        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Введи пароль.");
        }

        emailService.verifyCode(normalizedEmail, code);
        userRepository.create(normalizedEmail, password);
    }

    public void login(String email, String password) {
        String normalizedEmail = normalizeEmail(email);

        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("Введи пароль.");
        }

        Optional<String> savedPassword =
                userRepository.findPasswordByEmail(normalizedEmail);

        if (savedPassword.isEmpty() || !savedPassword.get().equals(password)) {
            throw new IllegalArgumentException("Неверная почта или пароль.");
        }
    }

    private String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Введи адрес электронной почты.");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }
}