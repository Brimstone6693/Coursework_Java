package ru.agenthub.util;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/** Форматирование значений для страниц: деньги, даты, остаток времени. */
public final class Format {

    private static final Locale RU = new Locale("ru", "RU");
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("HH:mm");

    private Format() {
    }

    /** 4900 -> «4 900 ₽». */
    public static String money(BigDecimal value) {
        if (value == null) {
            return "—";
        }
        DecimalFormat format = new DecimalFormat("#,##0", new DecimalFormatSymbols(RU));
        return format.format(value) + " \u20BD";
    }

    public static String dateTime(LocalDateTime value) {
        return value == null ? "—" : DATE_TIME.format(value);
    }

    public static String date(LocalDateTime value) {
        return value == null ? "—" : DATE.format(value);
    }

    public static String time(LocalDateTime value) {
        return value == null ? "—" : TIME.format(value);
    }

    /** Остаток до момента в формате мм:сс (для таймера песочницы). */
    public static String remaining(LocalDateTime until) {
        if (until == null) {
            return "00:00";
        }
        long seconds = ChronoUnit.SECONDS.between(LocalDateTime.now(), until);
        if (seconds < 0) {
            seconds = 0;
        }
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }

    /** 4.8 из DECIMAL(3,2), либо «—» если отзывов нет. */
    public static String rating(BigDecimal value) {
        if (value == null || value.compareTo(BigDecimal.ZERO) == 0) {
            return "—";
        }
        return value.setScale(1, BigDecimal.ROUND_HALF_UP).toPlainString();
    }

    /** «★★★★☆» для отзыва. */
    public static String stars(int rating) {
        StringBuilder builder = new StringBuilder(5);
        for (int i = 1; i <= 5; i++) {
            builder.append(i <= rating ? '\u2605' : '\u2606');
        }
        return builder.toString();
    }
}
