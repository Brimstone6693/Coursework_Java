package ru.agenthub.util;

import java.math.BigDecimal;
import java.util.regex.Pattern;

/** Проверка пользовательского ввода. Все ошибки — с текстом для пользователя. */
public final class Validators {

    private static final Pattern EMAIL =
            Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$");

    private Validators() {
    }

    public static String email(String value) throws AppException {
        String normalized = trim(value).toLowerCase();
        if (normalized.isEmpty()) {
            throw new AppException("Укажите e-mail");
        }
        if (!EMAIL.matcher(normalized).matches()) {
            throw new AppException("Некорректный e-mail: " + value);
        }
        if (normalized.length() > 255) {
            throw new AppException("E-mail слишком длинный");
        }
        return normalized;
    }

    public static String password(String value) throws AppException {
        if (value == null || value.length() < 6) {
            throw new AppException("Пароль должен быть не короче 6 символов");
        }
        if (value.length() > 100) {
            throw new AppException("Пароль слишком длинный");
        }
        return value;
    }

    public static String text(String value, String field, int maxLength) throws AppException {
        String normalized = trim(value);
        if (normalized.isEmpty()) {
            throw new AppException("Заполните поле «" + field + "»");
        }
        if (normalized.length() > maxLength) {
            throw new AppException("Поле «" + field + "» длиннее " + maxLength + " символов");
        }
        return normalized;
    }

    public static BigDecimal price(String value) throws AppException {
        try {
            BigDecimal parsed = new BigDecimal(trim(value).replace(',', '.').replace(" ", ""));
            if (parsed.compareTo(BigDecimal.ZERO) < 0) {
                throw new AppException("Цена не может быть отрицательной");
            }
            if (parsed.compareTo(new BigDecimal("100000000")) > 0) {
                throw new AppException("Цена слишком большая");
            }
            return parsed.setScale(2, BigDecimal.ROUND_HALF_UP);
        } catch (NumberFormatException e) {
            throw new AppException("Цена должна быть числом");
        }
    }

    public static int integer(String value, String field, int min, int max) throws AppException {
        try {
            int parsed = Integer.parseInt(trim(value));
            if (parsed < min || parsed > max) {
                throw new AppException("«" + field + "» должно быть от " + min + " до " + max);
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new AppException("«" + field + "» должно быть целым числом");
        }
    }

    public static int id(String value, String field) throws AppException {
        return integer(value, field, 1, Integer.MAX_VALUE);
    }

    /** Обрезает пробелы и null. */
    public static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    /** Переносы строк и HTML-теги в описании агента не нужны. */
    public static String plainText(String value) throws AppException {
        String normalized = trim(value);
        if (normalized.isEmpty()) {
            throw new AppException("Заполните описание");
        }
        return normalized;
    }
}
