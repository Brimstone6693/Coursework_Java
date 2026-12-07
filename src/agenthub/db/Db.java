package agenthub.db;

import agenthub.Config;
import agenthub.util.AppException;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Доступ к базе данных.
 *
 * Соединение одно, запросы выполняются под общим замком: для учебной нагрузки
 * этого достаточно, а пул соединений не нужен. Результат запроса возвращается
 * как список Map "имя колонки" -> значение: не нужно писать отдельные классы
 * сущностей и мапперы.
 */
public final class Db {

    private static final Object LOCK = new Object();

    private static Connection connection;

    private Db() {
    }

    /** Подключается к базе. При ошибке печатает инструкцию и завершает работу. */
    public static void connect() {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            connection = DriverManager.getConnection(
                    Config.DB_URL, Config.DB_USER, Config.DB_PASSWORD);
        } catch (Exception e) {
            System.out.println();
            System.out.println("НЕ УДАЛОСЬ ПОДКЛЮЧИТЬСЯ К БАЗЕ ДАННЫХ");
            System.out.println("  адрес:  " + Config.DB_URL);
            System.out.println("  ошибка: " + e.getMessage());
            System.out.println();
            System.out.println("Что проверить:");
            System.out.println("  1) MySQL запущен (в XAMPP - кнопка Start рядом с MySQL);");
            System.out.println("  2) база agenthub создана: выполните setup-db.bat (или setup-db.sh);");
            System.out.println("  3) логин и пароль root совпадают с настройками.");
            System.out.println("     Их можно задать: java -Ddb.password=... -jar ... либо");
            System.out.println("     переменными AGENTHUB_DB_USER и AGENTHUB_DB_PASSWORD.");
            System.exit(1);
        }
    }

    private static void reconnectIfNeeded() throws SQLException {
        if (connection == null || connection.isClosed()) {
            connection = DriverManager.getConnection(
                    Config.DB_URL, Config.DB_USER, Config.DB_PASSWORD);
        }
    }

    /** Единица работы с базой. */
    public interface Work<T> {
        T run(Connection c) throws Exception;
    }

    public static <T> T work(Work<T> block) throws Exception {
        synchronized (LOCK) {
            reconnectIfNeeded();
            return block.run(connection);
        }
    }

    public static List<Map<String, Object>> rows(String sql, Object... params) throws Exception {
        return work(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                bind(ps, params);
                try (ResultSet rs = ps.executeQuery()) {
                    return toList(rs);
                }
            }
        });
    }

    public static Map<String, Object> row(String sql, Object... params) throws Exception {
        List<Map<String, Object>> list = rows(sql, params);
        return list.isEmpty() ? null : list.get(0);
    }

    public static int update(String sql, Object... params) throws Exception {
        return work(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                bind(ps, params);
                return ps.executeUpdate();
            }
        });
    }

    /** INSERT с возвратом сгенерированного ключа. */
    public static int insert(String sql, Object... params) throws Exception {
        return work(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                bind(ps, params);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    return keys.next() ? keys.getInt(1) : 0;
                }
            }
        });
    }

    private static void bind(PreparedStatement ps, Object[] params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object value = params[i];
            if (value instanceof LocalDateTime) {
                ps.setTimestamp(i + 1, Timestamp.valueOf((LocalDateTime) value));
            } else {
                ps.setObject(i + 1, value);
            }
        }
    }

    private static List<Map<String, Object>> toList(ResultSet rs) throws SQLException {
        List<Map<String, Object>> list = new ArrayList<Map<String, Object>>();
        ResultSetMetaData meta = rs.getMetaData();
        int columns = meta.getColumnCount();
        while (rs.next()) {
            Map<String, Object> item = new LinkedHashMap<String, Object>();
            for (int i = 1; i <= columns; i++) {
                item.put(meta.getColumnLabel(i), rs.getObject(i));
            }
            list.add(item);
        }
        return list;
    }

    /** Запрос, который обязан вернуть строку: иначе ошибка бизнес-логики. */
    public static Map<String, Object> required(String sql, Object... params) throws Exception {
        Map<String, Object> result = row(sql, params);
        if (result == null) {
            throw new AppException("Запись не найдена");
        }
        return result;
    }
}
