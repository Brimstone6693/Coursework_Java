package ru.agenthub.service;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.UUID;

/**
 * Платёжный шлюз. В курсовой работе внешний биллинг имитируется,
 * но интерфейс оставлен таким, чтобы реальный провайдер подключался
 * заменой реализации.
 */
public interface BillingGateway {

    PaymentResult charge(BigDecimal amount, String description);

    /** Результат попытки списания. */
    final class PaymentResult {

        private final boolean success;
        private final String paymentId;
        private final String error;

        private PaymentResult(boolean success, String paymentId, String error) {
            this.success = success;
            this.paymentId = paymentId;
            this.error = error;
        }

        public static PaymentResult success(String paymentId) {
            return new PaymentResult(true, paymentId, null);
        }

        public static PaymentResult failure(String error) {
            return new PaymentResult(false, null, error);
        }

        public boolean isSuccess() {
            return success;
        }

        public String getPaymentId() {
            return paymentId;
        }

        public String getError() {
            return error;
        }
    }

    /** Тестовая реализация: сумма меньше 1 ₽ или «невалидная карта» отклоняются. */
    final class Simulated implements BillingGateway {

        @Override
        public PaymentResult charge(BigDecimal amount, String description) {
            if (amount == null || amount.compareTo(BigDecimal.ONE) < 0) {
                return PaymentResult.failure("Сумма платежа должна быть не меньше 1 ₽");
            }
            String marker = description == null ? "" : description.toLowerCase(Locale.ROOT);
            if (marker.contains("decline") || marker.contains("fail")) {
                return PaymentResult.failure("Банк отклонил платёж (тестовый сценарий)");
            }
            return PaymentResult.success("PAY-" + UUID.randomUUID().toString()
                    .substring(0, 12).toUpperCase(Locale.ROOT));
        }
    }
}
