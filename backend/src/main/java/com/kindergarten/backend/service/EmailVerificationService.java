package com.kindergarten.backend.service;

import jakarta.mail.MessagingException;
import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class EmailVerificationService {
    private static final Duration CODE_LIFETIME = Duration.ofMinutes(5);
    private static final Duration RESEND_DELAY = Duration.ofSeconds(60);
    private static final int MAX_ATTEMPTS = 3;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final String host;
    private final int port;
    private final String username;
    private final String password;
    private final String from;
    private final String provider;
    private final String resendApiKey;
    private final RestClient resendClient;
    private final Map<String, Challenge> challenges = new ConcurrentHashMap<>();

    public EmailVerificationService(
            @Value("${SMTP_HOST:smtp.gmail.com}") String host,
            @Value("${SMTP_PORT:587}") int port,
            @Value("${SMTP_USERNAME:}") String username,
            @Value("${SMTP_PASSWORD:}") String password,
            @Value("${EMAIL_PROVIDER:smtp}") String provider,
            @Value("${RESEND_API_KEY:}") String resendApiKey,
            @Value("${EMAIL_FROM:}") String emailFrom,
            RestClient.Builder restClientBuilder) {
        this.host = host;
        this.port = port;
        this.username = username;
        this.password = password;
        this.provider = provider.trim().toLowerCase(Locale.ROOT);
        this.from = emailFrom;
        this.resendApiKey = resendApiKey;
        this.resendClient = restClientBuilder
                .baseUrl("https://api.resend.com")
                .build();
    }

    public synchronized void requestCode(String email) {
        Instant now = Instant.now();
        Challenge previous = challenges.get(email);
        if (previous != null && now.isBefore(previous.createdAt.plus(RESEND_DELAY))) {
            throw new IllegalArgumentException("Код уже отправлен. Подождите минуту и попробуйте снова.");
        }

        if ("smtp".equals(provider)
                && (username.isBlank() || password.isBlank() || host.isBlank() || port < 1 || port > 65535)) {
            throw new EmailDeliveryException();
        }
        if ("resend".equals(provider) && (resendApiKey.isBlank() || from.isBlank())) {
            throw new EmailDeliveryException("Для Resend задайте RESEND_API_KEY и EMAIL_FROM.");
        }
        if (!"smtp".equals(provider) && !"resend".equals(provider)) {
            throw new EmailDeliveryException("EMAIL_PROVIDER должен быть smtp или resend.");
        }

        String code = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        try {
            if ("resend".equals(provider)) {
                resendClient.post()
                        .uri("/emails")
                        .header("Authorization", "Bearer " + resendApiKey)
                        .body(Map.of(
                                "from", from,
                                "to", List.of(email),
                                "subject", "Код подтверждения регистрации",
                                "text", "Ваш код подтверждения: " + code + "\nКод действует 5 минут."))
                        .retrieve()
                        .toBodilessEntity();
            } else {
                Properties properties = new Properties();
                properties.put("mail.smtp.host", host);
                properties.put("mail.smtp.port", Integer.toString(port));
                properties.put("mail.smtp.auth", "true");
                properties.put("mail.smtp.starttls.enable", "true");
                properties.put("mail.smtp.starttls.required", "true");
                properties.put("mail.smtp.connectiontimeout", "10000");
                properties.put("mail.smtp.timeout", "10000");
                properties.put("mail.smtp.writetimeout", "10000");

                Session session = Session.getInstance(properties);
                MimeMessage message = new MimeMessage(session);
                message.setFrom(new InternetAddress(username));
                message.setRecipients(Message.RecipientType.TO, email);
                message.setSubject("Код входа", StandardCharsets.UTF_8.name());
                message.setText("Ваш код: " + code, StandardCharsets.UTF_8.name());
                try (Transport transport = session.getTransport("smtp")) {
                    transport.connect(host, username, password);
                    transport.sendMessage(message, message.getAllRecipients());
                }
            }
        } catch (MessagingException | RestClientException error) {
            throw new EmailDeliveryException(error);
        }

        challenges.put(email, new Challenge(hash(code), Instant.now()));
    }

    public void verifyCode(String email, String code) {
        if (code == null || !code.matches("\\d{6}")) {
            throw new IllegalArgumentException("Введите шестизначный код из письма.");
        }
        Challenge challenge = challenges.get(email);
        if (challenge == null) {
            throw new IllegalArgumentException("Сначала запросите код подтверждения.");
        }

        synchronized (challenge) {
            if (Instant.now().isAfter(challenge.createdAt.plus(CODE_LIFETIME))) {
                challenges.remove(email, challenge);
                throw new IllegalArgumentException("Срок действия кода истёк. Запросите новый.");
            }
            if (challenge.attempts >= MAX_ATTEMPTS) {
                challenges.remove(email, challenge);
                throw new IllegalArgumentException("Попытки закончились. Запросите новый код.");
            }

            challenge.attempts++;
            if (!MessageDigest.isEqual(
                    challenge.codeHash.getBytes(StandardCharsets.US_ASCII),
                    hash(code).getBytes(StandardCharsets.US_ASCII))) {
                if (challenge.attempts >= MAX_ATTEMPTS) {
                    challenges.remove(email, challenge);
                    throw new IllegalArgumentException("Попытки закончились. Запросите новый код.");
                }
                throw new IllegalArgumentException(
                        "Неверный код. Осталось попыток: " + (MAX_ATTEMPTS - challenge.attempts) + ".");
            }
            challenges.remove(email, challenge);
        }
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("Не удалось обработать код подтверждения.", error);
        }
    }

    public static class EmailDeliveryException extends RuntimeException {
        public EmailDeliveryException() {
            super("Отправка писем не настроена. Администратор должен указать SMTP_USERNAME и SMTP_PASSWORD.");
        }

        public EmailDeliveryException(String message) {
            super(message);
        }

        public EmailDeliveryException(Throwable cause) {
            super("Не удалось отправить письмо с кодом. Проверьте настройки почтовой доставки.", cause);
        }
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
