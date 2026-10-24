package services;

import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

public class EmailService {
    private static final Duration CODE_LIFETIME = Duration.ofMinutes(5);
    private static final Duration RESEND_DELAY = Duration.ofSeconds(60);
    private static final int MAX_ATTEMPTS = 3;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String SMTP_HOST = "smtp.gmail.com";
    private static final String SMTP_PORT = "587";
    private static final String SMTP_USERNAME = "poopezdead@gmail.com";
    private static final String SMTP_PASSWORD = "ijfx apke dmio eive";

    private final Map<String, Challenge> challenges = new ConcurrentHashMap<>();

    public synchronized void requestCode(String email) {
        String normalizedEmail = normalizeEmail(email);
        Challenge previous = challenges.get(normalizedEmail);
        Instant now = Instant.now();

        if (previous != null && now.isBefore(previous.createdAt.plus(RESEND_DELAY))) {
            throw new IllegalStateException("Код уже был отправлен. Подожди немного.");
        }

        String code = generateCode();
        try {
            sendEmail(normalizedEmail, code);
        } catch (MessagingException error) {
            throw new IllegalStateException("Не удалось отправить письмо. Проверь SMTP-настройки.", error);
        }

        challenges.put(normalizedEmail, new Challenge(hash(code), Instant.now()));
    }

    public void verifyCode(String email, String code) {
        String normalizedEmail = normalizeEmail(email);
        if (code == null || !code.matches("\\d{6}")) {
            throw new IllegalArgumentException("Введи шестизначный код из письма.");
        }

        Challenge challenge = challenges.get(normalizedEmail);
        if (challenge == null) {
            throw new IllegalStateException("Сначала запроси код для входа.");
        }

        synchronized (challenge) {
            if (Instant.now().isAfter(challenge.createdAt.plus(CODE_LIFETIME))) {
                challenges.remove(normalizedEmail, challenge);
                throw new IllegalStateException("Срок действия кода истёк. Запроси новый код.");
            }

            if (challenge.attempts >= MAX_ATTEMPTS) {
                challenges.remove(normalizedEmail, challenge);
                throw new IllegalStateException("Попытки закончились. Запроси новый код.");
            }

            challenge.attempts++;
            boolean matches = MessageDigest.isEqual(
                    challenge.codeHash.getBytes(StandardCharsets.US_ASCII),
                    hash(code).getBytes(StandardCharsets.US_ASCII)
            );

            if (!matches) {
                if (challenge.attempts >= MAX_ATTEMPTS) {
                    challenges.remove(normalizedEmail, challenge);
                    throw new IllegalStateException("Попытки закончились. Запроси новый код.");
                }
                throw new IllegalArgumentException(
                        "Неверный код. Осталось попыток: " + (MAX_ATTEMPTS - challenge.attempts) + "."
                );
            }

            challenges.remove(normalizedEmail, challenge);
        }
    }

    private void sendEmail(String email, String code) throws MessagingException {
        String host = SMTP_HOST;
        String port = SMTP_PORT;
        String username = SMTP_USERNAME;
        String password = SMTP_PASSWORD;
        Properties properties = new Properties();
        properties.put("mail.smtp.host", host);
        properties.put("mail.smtp.port", port);
        properties.put("mail.smtp.auth", "true");
        properties.put("mail.smtp.starttls.enable", "true");
        properties.put("mail.smtp.starttls.required", "true");
        properties.put("mail.smtp.connectiontimeout", "10000");
        properties.put("mail.smtp.timeout", "10000");
        properties.put("mail.smtp.writetimeout", "10000");

        Session session = Session.getInstance(properties);
        MimeMessage message = new MimeMessage(session);
        message.setFrom(new InternetAddress(username));
        message.setRecipients(
                Message.RecipientType.TO,
                InternetAddress.parse(email, true)
        );
        message.setSubject("Код входа", "UTF-8");
        message.setText("Ваш код: " + code, "UTF-8");

        try (Transport transport = session.getTransport("smtp")) {
            transport.connect(host, username, password);
            transport.sendMessage(message, message.getAllRecipients());
        }
    }

    private String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Введи адрес электронной почты.");
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (!normalizedEmail.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException("Введи корректный адрес электронной почты.");
        }
        return normalizedEmail;
    }

    private String generateCode() {
        return String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
    }

    private String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("Не удалось обработать код.", error);
        }
    }

    private String requiredSetting(String name) {
        String value = setting(name, null);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Не задана переменная окружения " + name + ".");
        }
        return value;
    }

    private String setting(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? defaultValue : value.trim();
    }

    private static final class Challenge {
        private final String codeHash;
        private final Instant createdAt;
        private int attempts;

        private Challenge(String codeHash, Instant createdAt) {
            this.codeHash = codeHash;
            this.createdAt = createdAt;
        }
    }
}
