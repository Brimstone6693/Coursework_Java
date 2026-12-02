package ru.agenthub.entity;

/**
 * Перечисления предметной области.
 *
 * Значения совпадают с ENUM-полями базы данных, поэтому в JDBC они
 * сохраняются как name(), а читаются через valueOf.
 */
public final class Enums {

    private Enums() {
    }

    /** Значение, у которого есть человекочитаемая подпись для интерфейса. */
    public interface Labeled {
        String label();
    }

    public enum Role implements Labeled {
        BUYER("Покупатель"),
        SELLER("Продавец"),
        ADMIN("Администратор");

        private final String label;

        Role(String label) {
            this.label = label;
        }

        @Override
        public String label() {
            return label;
        }
    }

    public enum VerificationStatus implements Labeled {
        NOT_SUBMITTED("Не подана"),
        PENDING("На проверке"),
        APPROVED("Подтверждён"),
        REJECTED("Отклонён");

        private final String label;

        VerificationStatus(String label) {
            this.label = label;
        }

        @Override
        public String label() {
            return label;
        }
    }

    public enum ModerationStatus implements Labeled {
        DRAFT("Черновик"),
        PENDING("На модерации"),
        APPROVED("Одобрено"),
        REJECTED("Отклонено");

        private final String label;

        ModerationStatus(String label) {
            this.label = label;
        }

        @Override
        public String label() {
            return label;
        }
    }

    public enum PriceModel implements Labeled {
        ONE_TIME("Разово", "единоразово"),
        SUBSCRIPTION("Подписка", "в месяц"),
        PER_REQUEST("За запрос", "за запрос");

        private final String label;
        private final String unit;

        PriceModel(String label, String unit) {
            this.label = label;
            this.unit = unit;
        }

        @Override
        public String label() {
            return label;
        }

        public String unit() {
            return unit;
        }
    }

    public enum OrderType implements Labeled {
        ONE_TIME("Разовый доступ"),
        SUBSCRIPTION("Подписка");

        private final String label;

        OrderType(String label) {
            this.label = label;
        }

        @Override
        public String label() {
            return label;
        }
    }

    public enum OrderStatus implements Labeled {
        CREATED("Создан"),
        AWAITING_PAYMENT("Ожидает оплаты"),
        PAID("Оплачен"),
        ACTIVE("Активен"),
        COMPLETED("Завершён"),
        CANCELLED("Отменён"),
        REFUNDED("Возврат");

        private final String label;

        OrderStatus(String label) {
            this.label = label;
        }

        @Override
        public String label() {
            return label;
        }

        public boolean grantsAccess() {
            return this == ACTIVE || this == COMPLETED;
        }
    }

    public enum ReviewStatus implements Labeled {
        PENDING("На проверке"),
        PUBLISHED("Опубликован"),
        REJECTED("Отклонён");

        private final String label;

        ReviewStatus(String label) {
            this.label = label;
        }

        @Override
        public String label() {
            return label;
        }
    }

    public enum SandboxStatus implements Labeled {
        ACTIVE("Активна"),
        EXPIRED("Истекла"),
        CLOSED("Закрыта");

        private final String label;

        SandboxStatus(String label) {
            this.label = label;
        }

        @Override
        public String label() {
            return label;
        }
    }

    /** Разбор значения из формы: неизвестное значение даёт fallback. */
    public static <E extends Enum<E>> E parse(Class<E> type, String raw, E fallback) {
        if (raw == null) {
            return fallback;
        }
        String normalized = raw.trim();
        for (E value : type.getEnumConstants()) {
            if (value.name().equalsIgnoreCase(normalized)) {
                return value;
            }
        }
        return fallback;
    }
}
