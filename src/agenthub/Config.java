package agenthub;

/**
 * Настройки приложения.
 *
 * Значения можно менять тремя способами (в порядке приоритета):
 *   1) параметром запуска:  java -Dport=8081 -Ddb.password=secret ...
 *   2) переменной окружения: AGENTHUB_PORT, AGENTHUB_DB_URL и т.д.
 *   3) значением по умолчанию из этого файла.
 *
 * По умолчанию рассчитан на локальный MySQL/XAMPP: root без пароля, база agenthub.
 */
public final class Config {

    /** Порт встроенного веб-сервера. */
    public static final int PORT = intValue("port", "AGENTHUB_PORT", 8080);

    /** Адрес базы данных. */
    public static final String DB_URL = value("db.url", "AGENTHUB_DB_URL",
            "jdbc:mysql://127.0.0.1:3306/agenthub"
            + "?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Europe/Moscow"
            + "&useSSL=false&allowPublicKeyRetrieval=true");

    public static final String DB_USER = value("db.user", "AGENTHUB_DB_USER", "root");
    public static final String DB_PASSWORD = value("db.password", "AGENTHUB_DB_PASSWORD", "");

    /** Сколько карточек на странице каталога. */
    public static final int PAGE_SIZE = 6;

    /** Лимиты песочницы: время жизни и число запросов. */
    public static final int SANDBOX_MINUTES = 15;
    public static final int SANDBOX_REQUESTS = 6;

    private Config() {
    }

    private static String value(String property, String environment, String fallback) {
        String fromProperty = System.getProperty(property);
        if (fromProperty != null && !fromProperty.isEmpty()) {
            return fromProperty;
        }
        String fromEnvironment = System.getenv(environment);
        if (fromEnvironment != null && !fromEnvironment.isEmpty()) {
            return fromEnvironment;
        }
        return fallback;
    }

    private static int intValue(String property, String environment, int fallback) {
        String raw = value(property, environment, String.valueOf(fallback));
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
