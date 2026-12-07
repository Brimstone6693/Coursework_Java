package agenthub.service;

import agenthub.db.Db;
import agenthub.db.Values;
import agenthub.util.AppException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * БП-7. Отзывы и пересчёт рейтинга.
 *
 * Отзыв можно оставить только по завершённому заказу и только один раз
 * (в БД это дополнительно закреплено UNIQUE(order_id)). Публикация отзыва
 * сразу пересчитывает средний рейтинг агента в том же запросе.
 */
public final class ReviewService {

    private ReviewService() {
    }

    public static int add(int buyerId, int orderId, int rating, String comment) throws Exception {
        Map<String, Object> order = Db.row("SELECT * FROM orders WHERE id = ? AND buyer_id = ?",
                orderId, buyerId);
        if (order == null) {
            throw new AppException("Заказ не найден");
        }
        if (!"COMPLETED".equals(Values.str(order, "status"))) {
            throw new AppException("Отзыв доступен после завершения заказа");
        }
        if (Db.row("SELECT id FROM reviews WHERE order_id = ?", orderId) != null) {
            throw new AppException("По этому заказу отзыв уже оставлен");
        }
        int score = Math.max(1, Math.min(5, rating));
        String text = comment == null ? "" : comment.trim();

        int reviewId = Db.insert("INSERT INTO reviews (order_id, buyer_id, agent_id, rating,"
                        + " comment, status) VALUES (?, ?, ?, ?, ?, 'PENDING')",
                orderId, buyerId, Values.num(order, "agent_id"), score,
                text.isEmpty() ? null : text);
        Audit.log(buyerId, "REVIEW_CREATED", "reviews", reviewId,
                "Отзыв по заказу #" + orderId + ", оценка " + score);
        return reviewId;
    }

    /**
     * Модерация отзыва. При публикации возвращает новый рейтинг агента,
     * при отклонении — null.
     */
    public static BigDecimal moderate(int reviewId, int adminId, boolean approve)
            throws Exception {
        Map<String, Object> review = Db.row("SELECT * FROM reviews WHERE id = ?", reviewId);
        if (review == null) {
            throw new AppException("Отзыв не найден");
        }
        if (!"PENDING".equals(Values.str(review, "status"))) {
            throw new AppException("Отзыв уже проверен");
        }

        Db.update("UPDATE reviews SET status = ?, moderated_by = ?, moderated_at = ? WHERE id = ?",
                approve ? "PUBLISHED" : "REJECTED", adminId, java.time.LocalDateTime.now(),
                reviewId);

        if (!approve) {
            Audit.log(adminId, "REVIEW_REJECTED", "reviews", reviewId, "Отзыв отклонён");
            return null;
        }

        int agentId = Values.num(review, "agent_id");
        Db.update("UPDATE ai_agents SET rating_avg = COALESCE((SELECT ROUND(AVG(rating),2)"
                + " FROM reviews WHERE agent_id = ? AND status = 'PUBLISHED'), 0)"
                + " WHERE id = ?", agentId, agentId);
        BigDecimal rating = Values.dec(Db.row("SELECT rating_avg FROM ai_agents WHERE id = ?",
                agentId), "rating_avg");
        Audit.log(adminId, "REVIEW_PUBLISHED", "reviews", reviewId,
                "Опубликован, рейтинг агента #" + agentId + " пересчитан: " + rating);
        return rating;
    }

    public static List<Map<String, Object>> publishedForAgent(int agentId) throws Exception {
        return Db.rows("SELECT r.*, u.full_name AS buyer_name FROM reviews r"
                + " JOIN users u ON u.id = r.buyer_id"
                + " WHERE r.agent_id = ? AND r.status = 'PUBLISHED'"
                + " ORDER BY r.created_at DESC", agentId);
    }

    public static List<Map<String, Object>> pending() throws Exception {
        return Db.rows("SELECT r.*, u.full_name AS buyer_name, a.title AS agent_title"
                + " FROM reviews r JOIN users u ON u.id = r.buyer_id"
                + " JOIN ai_agents a ON a.id = r.agent_id"
                + " WHERE r.status = 'PENDING' ORDER BY r.created_at");
    }
}
