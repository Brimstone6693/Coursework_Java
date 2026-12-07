package agenthub.db;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Чтение значений из строки результата (Map).
 * Избавляет страницы от приведений типов и проверок на null.
 */
public final class Values {

    private Values() {
    }

    public static String str(Map<String, Object> row, String column) {
        Object value = row == null ? null : row.get(column);
        return value == null ? "" : String.valueOf(value);
    }

    public static int num(Map<String, Object> row, String column) {
        Object value = row == null ? null : row.get(column);
        return value instanceof Number ? ((Number) value).intValue() : 0;
    }

    public static Integer ref(Map<String, Object> row, String column) {
        Object value = row == null ? null : row.get(column);
        return value instanceof Number ? Integer.valueOf(((Number) value).intValue()) : null;
    }

    public static BigDecimal dec(Map<String, Object> row, String column) {
        Object value = row == null ? null : row.get(column);
        if (value instanceof BigDecimal) {
            return (BigDecimal) value;
        }
        return value == null ? BigDecimal.ZERO : new BigDecimal(String.valueOf(value));
    }

    /**
     * Дата из строки результата.
     * Connector/J 8 возвращает DATETIME как LocalDateTime, старые версии - как Timestamp,
     * поэтому поддерживаются оба варианта.
     */
    public static LocalDateTime date(Map<String, Object> row, String column) {
        Object value = row == null ? null : row.get(column);
        if (value instanceof Timestamp) {
            return ((Timestamp) value).toLocalDateTime();
        }
        if (value instanceof LocalDateTime) {
            return (LocalDateTime) value;
        }
        return null;
    }

    public static boolean flag(Map<String, Object> row, String column) {
        Object value = row == null ? null : row.get(column);
        if (value instanceof Boolean) {
            return ((Boolean) value).booleanValue();
        }
        return value instanceof Number && ((Number) value).intValue() != 0;
    }
}
