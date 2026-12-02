package ru.agenthub.util;

/**
 * Ошибка бизнес-правила: сообщение можно показывать пользователю как есть.
 * Например: «нельзя оставить отзыв по незавершённому заказу».
 *
 * Наследуется от RuntimeException осознанно: это не сбой программы,
 * а ожидаемый отказ, который обрабатывает веб-слой. Так сигнатура
 * методов не обрастает throws на каждом уровне.
 */
public class AppException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public AppException(String message) {
        super(message);
    }

    public AppException(String message, Throwable cause) {
        super(message, cause);
    }
}
