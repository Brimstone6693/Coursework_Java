package agenthub.util;

/**
 * Ошибка бизнес-правила: сообщение можно показывать пользователю как есть.
 * Например: "отзыв доступен после завершения заказа".
 */
public class AppException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public AppException(String message) {
        super(message);
    }
}
