package ru.mirea.kindergarten.android.util;

import java.util.Locale;

public final class EnrollmentPresentation {
    private EnrollmentPresentation() {}

    public static String status(String value) {
        if (value == null) return "Неизвестно";
        return switch (value) {
            case "NEW" -> "Новая";
            case "REVIEW" -> "На рассмотрении";
            case "APPROVED" -> "Одобрена";
            case "REJECTED" -> "Отклонена";
            case "ENROLLED" -> "Зачислена";
            case "ARCHIVED" -> "В архиве";
            default -> value;
        };
    }

    public static String priorityLevel(int score) {
        if (score < 0 || score > 100) throw new IllegalArgumentException("Приоритет должен быть от 0 до 100");
        if (score <= 33) return "Низкий";
        if (score <= 66) return "Средний";
        return "Высокий";
    }

    public static boolean validPassword(String value) {
        if (value == null || value.length() < 10 || value.length() > 72) return false;
        boolean upper = false;
        boolean lower = false;
        boolean digit = false;
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            upper |= Character.isUpperCase(character);
            lower |= Character.isLowerCase(character);
            digit |= Character.isDigit(character);
        }
        return upper && lower && digit;
    }

    public static String formatDate(String value) {
        if (isBlank(value)) return "—";
        return value.replace('T', ' ');
    }

    public static String normalizeTag(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
