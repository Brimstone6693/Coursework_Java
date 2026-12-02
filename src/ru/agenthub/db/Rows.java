package ru.agenthub.db;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import ru.agenthub.entity.Enums;

/** Помощники чтения/записи значений JDBC, чтобы не дублировать их в каждом DAO. */
public final class Rows {

    private Rows() {
    }

    public static LocalDateTime dateTime(ResultSet rs, String column) throws SQLException {
        Timestamp value = rs.getTimestamp(column);
        return value == null ? null : value.toLocalDateTime();
    }

    public static void setDateTime(PreparedStatement ps, int index, LocalDateTime value)
            throws SQLException {
        if (value == null) {
            ps.setNull(index, java.sql.Types.TIMESTAMP);
        } else {
            ps.setTimestamp(index, Timestamp.valueOf(value));
        }
    }

    /** Чтение ENUM-поля: null остаётся null. */
    public static <E extends Enum<E>> E enumValue(ResultSet rs, String column, Class<E> type)
            throws SQLException {
        String raw = rs.getString(column);
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        try {
            return Enum.valueOf(type, raw);
        } catch (IllegalArgumentException e) {
            throw new SQLException("Неизвестное значение " + type.getSimpleName()
                    + " в БД: " + raw, e);
        }
    }

    /** Значение для записи в ENUM-колонку. */
    public static String name(Enum<?> value) {
        return value == null ? null : value.name();
    }

    /** Экранирование LIKE-шаблона: % и _ в запросе пользователя не должны работать. */
    public static String likePattern(String raw) {
        return "%" + raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }

    public static int toInt(Integer value) {
        return value == null ? 0 : value;
    }
}
