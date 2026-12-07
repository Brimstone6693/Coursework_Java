package agenthub.service;

import agenthub.db.Db;
import agenthub.db.Values;
import agenthub.util.AppException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * БП-6. Оформление, оплата и активация заказа.
 *
 * Заказ создаётся со статусом AWAITING_PAYMENT, сумма копируется из карточки
 * (цена может измениться позже). После успешной оплаты заказ становится ACTIVE
 * и фиксируется выдача доступа. Отказ платёжного шлюза оставляет заказ
 * неоплаченным, чтобы попытку можно было повторить.
 */
public final class OrderService {

    /** Срок подписки в днях. */
    private static final int SUBSCRIPTION_DAYS = 30;

    private OrderService() {
    }

    /** Создаёт заказ или возвращает уже созданный неоплаченный. */
    public static Map<String, Object> createOrGet(int buyerId, int agentId) throws Exception {
        Map<String, Object> agent = CatalogService.findAgent(agentId);
        if (!CatalogService.isPublished(agent)) {
            throw new AppException("Агент недоступен для покупки");
        }
        if (Values.num(agent, "seller_id") == buyerId) {
            throw new AppException("Нельзя купить собственного агента");
        }

        Map<String, Object> existing = Db.row(
                "SELECT * FROM orders WHERE buyer_id = ? AND agent_id = ?"
                + " AND status IN ('CREATED','AWAITING_PAYMENT') ORDER BY id DESC LIMIT 1",
                buyerId, agentId);
        if (existing != null) {
            return existing;
        }

        String type = "SUBSCRIPTION".equals(Values.str(agent, "price_model"))
                ? "SUBSCRIPTION" : "ONE_TIME";
        int id = Db.insert("INSERT INTO orders (buyer_id, agent_id, order_type, amount, status)"
                        + " VALUES (?, ?, ?, ?, 'AWAITING_PAYMENT')",
                buyerId, agentId, type, Values.dec(agent, "price"));
        Audit.log(buyerId, "ORDER_CREATED", "orders", id,
                "Заказ на «" + Values.str(agent, "title") + "»");
        return Db.required("SELECT * FROM orders WHERE id = ?", id);
    }

    /** Проводит оплату. Возвращает обновлённый заказ. */
    public static Map<String, Object> pay(int orderId, int buyerId, String method)
            throws Exception {
        Map<String, Object> order = Db.row("SELECT * FROM orders WHERE id = ?", orderId);
        if (order == null || Values.num(order, "buyer_id") != buyerId) {
            throw new AppException("Заказ не найден");
        }
        String status = Values.str(order, "status");
        if (!"AWAITING_PAYMENT".equals(status) && !"CREATED".equals(status)) {
            throw new AppException("Заказ уже оплачен");
        }
        if ("fail".equals(method)) {
            Audit.log(buyerId, "PAYMENT_FAILED", "orders", orderId,
                    "Отказ платёжного шлюза (тестовый сценарий)");
            throw new AppException("Платёж отклонён: банк отклонил операцию");
        }

        String paymentId = "PAY-" + UUID.randomUUID().toString()
                .substring(0, 8).toUpperCase(Locale.ROOT);
        LocalDateTime expiresAt = "SUBSCRIPTION".equals(Values.str(order, "order_type"))
                ? LocalDateTime.now().plusDays(SUBSCRIPTION_DAYS) : null;
        Db.update("UPDATE orders SET status = 'ACTIVE', payment_id = ?, paid_at = ?,"
                        + " access_granted_at = ?, expires_at = ? WHERE id = ?",
                paymentId, LocalDateTime.now(), LocalDateTime.now(), expiresAt, orderId);
        Audit.log(buyerId, "ORDER_PAID", "orders", orderId, "Платёж " + paymentId);
        Audit.log(buyerId, "ACCESS_GRANTED", "orders", orderId,
                "Доступ к агенту выдан сразу после оплаты");
        return Db.required("SELECT * FROM orders WHERE id = ?", orderId);
    }

    /** Завершение заказа: после него доступен отзыв (БП-7). */
    public static void complete(int orderId, int buyerId) throws Exception {
        Map<String, Object> order = Db.row("SELECT * FROM orders WHERE id = ? AND buyer_id = ?",
                orderId, buyerId);
        if (order == null) {
            throw new AppException("Заказ не найден");
        }
        if (!"ACTIVE".equals(Values.str(order, "status"))) {
            throw new AppException("Завершить можно только активный заказ");
        }
        Db.update("UPDATE orders SET status = 'COMPLETED' WHERE id = ?", orderId);
        Audit.log(buyerId, "ORDER_COMPLETED", "orders", orderId,
                "Заказ завершён, доступен отзыв");
    }

    public static Map<String, Object> find(int orderId) throws Exception {
        return Db.row("SELECT * FROM orders WHERE id = ?", orderId);
    }

    /** Заказы покупателя вместе со статусом отзыва — для страницы «Мои заказы». */
    public static List<Map<String, Object>> byBuyer(int buyerId) throws Exception {
        return Db.rows("SELECT o.*, a.title AS agent_title, r.id AS review_id,"
                + " r.status AS review_status FROM orders o"
                + " JOIN ai_agents a ON a.id = o.agent_id"
                + " LEFT JOIN reviews r ON r.order_id = o.id"
                + " WHERE o.buyer_id = ? ORDER BY o.created_at DESC, o.id DESC", buyerId);
    }
}
