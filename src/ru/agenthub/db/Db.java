package ru.agenthub.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import ru.agenthub.util.AppException;

/**
 * Доступ к базе данных: собственный пул соединений и помощники для запросов.
 *
 * Пул нужен, чтобы не открывать соединение на каждый HTTP-запрос: соединения
 * создаются один раз при старте приложения и переиспользуются.
 */
public final class Db {

    /** Сколько соединений держим открытыми. */
    private static final int POOL_SIZE = 8;
    /** Сколько ждать свободное соединение, прежде чем вернуть ошибку. */
    private static final int WAIT_SECONDS = 5;

    /** Параметры по умолчанию: локальный MySQL / MariaDB из XAMPP. */
    public static final String DEFAULT_URL =
            "jdbc:mysql://127.0.0.1:3306/agenthub"
            + "?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Europe/Moscow"
            + "&useSSL=false&allowPublicKeyRetrieval=true";
    public static final String DEFAULT_USER = "root";
    public static final String DEFAULT_PASSWORD = "";

    private static final BlockingQueue<Connection> FREE = new ArrayBlockingQueue<Connection>(POOL_SIZE);
    private static volatile boolean started;
    private static String url;
    private static String user;
    private static String password;

    private Db() {
    }

    /** Открывает пул. Повторный вызов безопасен. */
    public static synchronized void init(String jdbcUrl, String dbUser, String dbPassword) throws SQLException {
        if (started) {
            return;
        }
        url = jdbcUrl;
        user = dbUser;
        password = dbPassword;
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException("Не найден драйвер MySQL (mysql-connector-j). "
                    + "Положите jar в WEB-INF/lib.", e);
        }
        try {
            for (int i = 0; i < POOL_SIZE; i++) {
                FREE.add(open());
            }
            started = true;
        } catch (SQLException e) {
            throw new SQLException("Не удалось подключиться к БД " + url + ": " + e.getMessage(), e);
        }
    }

    /** Конфигурация из системных свойств, если приложение запущено вне Tomcat. */
    public static void initFromSystemProperties() throws SQLException {
        init(
                System.getProperty("agenthub.db.url", DEFAULT_URL),
                System.getProperty("agenthub.db.user", DEFAULT_USER),
                System.getProperty("agenthub.db.password", DEFAULT_PASSWORD));
    }

    public static boolean isStarted() {
        return started;
    }

    public static String getUrl() {
        return url;
    }

    private static Connection open() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    private static Connection borrow() throws SQLException {
        try {
            Connection connection = FREE.poll(WAIT_SECONDS, TimeUnit.SECONDS);
            if (connection == null) {
                throw new SQLException("Нет свободных соединений в пуле");
            }
            if (connection.isClosed()) {
                connection = open();
            }
            return connection;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SQLException("Ожидание соединения прервано", e);
        }
    }

    private static void giveBack(Connection connection) {
        if (connection == null) {
            return;
        }
        if (!FREE.offer(connection)) {
            try {
                connection.close();
            } catch (SQLException ignored) {
                // закрывать нечего
            }
        }
    }

    /** Выполняет работу с соединением и возвращает его в пул. */
    public static <T> T read(SqlWork<T> work) throws SQLException, AppException {
        Connection connection = borrow();
        try {
            return work.run(connection);
        } finally {
            giveBack(connection);
        }
    }

    /**
     * Выполняет работу в транзакции: при ошибке изменения откатываются.
     * Нужен там, где меняются две таблицы сразу (оплата, публикация отзыва).
     */
    public static <T> T tx(SqlWork<T> work) throws SQLException, AppException {
        Connection connection = borrow();
        boolean previousAutoCommit = connection.getAutoCommit();
        try {
            connection.setAutoCommit(false);
            T result = work.run(connection);
            connection.commit();
            return result;
        } catch (SQLException | RuntimeException e) {
            try {
                connection.rollback();
            } catch (SQLException rollbackError) {
                e.addSuppressed(rollbackError);
            }
            throw e;
        } finally {
            connection.setAutoCommit(previousAutoCommit);
            giveBack(connection);
        }
    }

    /** Что именно делать с соединением. Ошибка бизнес-правила откатывает транзакцию. */
    public interface SqlWork<T> {
        T run(Connection connection) throws SQLException, AppException;
    }

    /** Закрывает все соединения (вызывается при остановке приложения). */
    public static synchronized void shutdown() {
        if (!started) {
            return;
        }
        Connection connection;
        while ((connection = FREE.poll()) != null) {
            try {
                connection.close();
            } catch (SQLException ignored) {
                // молча
            }
        }
        started = false;
    }
}
