package agenthub.service;

import agenthub.db.Db;
import agenthub.db.Values;
import agenthub.util.AppException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * БП-2 и БП-3 со стороны администратора: очереди на проверку и решения.
 *
 * Изменять статус можно только у заявки/карточки, которая действительно ждёт
 * проверки: повторное решение отклоняется, чтобы статусы не «прыгали».
 */
public final class ModerationService {

    private ModerationService() {
    }

    public static List<Map<String, Object>> pendingSellers() throws Exception {
        return Db.rows("SELECT * FROM users WHERE role = 'SELLER'"
                + " AND seller_verification_status = 'PENDING' ORDER BY created_at");
    }

    public static List<Map<String, Object>> pendingAgents() throws Exception {
        return Db.rows("SELECT a.*, u.full_name AS seller_name FROM ai_agents a"
                + " JOIN users u ON u.id = a.seller_id"
                + " WHERE a.moderation_status = 'PENDING' ORDER BY a.created_at");
    }

    /** Решение по продавцу: APPROVED или REJECTED. */
    public static void decideSeller(int sellerId, int adminId, boolean approve,
                                    String comment) throws Exception {
        Map<String, Object> seller = Db.row("SELECT * FROM users WHERE id = ?", sellerId);
        if (seller == null || !"SELLER".equals(Values.str(seller, "role"))) {
            throw new AppException("Продавец не найден");
        }
        if (!"PENDING".equals(Values.str(seller, "seller_verification_status"))) {
            throw new AppException("Заявка не находится на проверке");
        }
        String reason = comment == null ? "" : comment.trim();
        if (!approve && reason.isEmpty()) {
            throw new AppException("Укажите причину отказа");
        }

        Db.update("UPDATE users SET seller_verification_status = ? WHERE id = ?",
                approve ? "APPROVED" : "REJECTED", sellerId);
        Audit.log(adminId, approve ? "SELLER_VERIFICATION_APPROVED"
                        : "SELLER_VERIFICATION_REJECTED", "users", sellerId,
                approve ? "Продавец верифицирован" : "Заявка отклонена: " + reason);
    }

    /** Решение по карточке: публикация или отклонение с комментарием. */
    public static void decideAgent(int agentId, int adminId, boolean approve, String comment)
            throws Exception {
        Map<String, Object> agent = Db.row("SELECT * FROM ai_agents WHERE id = ?", agentId);
        if (agent == null) {
            throw new AppException("Карточка не найдена");
        }
        if (!"PENDING".equals(Values.str(agent, "moderation_status"))) {
            throw new AppException("Карточка не находится на модерации");
        }
        String reason = comment == null ? "" : comment.trim();
        if (!approve && reason.isEmpty()) {
            throw new AppException("Укажите комментарий для продавца");
        }

        Db.update("UPDATE ai_agents SET moderation_status = ?, moderation_comment = ?,"
                        + " moderated_by = ?, moderated_at = ?, is_published = ? WHERE id = ?",
                approve ? "APPROVED" : "REJECTED", approve ? null : reason,
                adminId, LocalDateTime.now(), approve ? 1 : 0, agentId);
        Audit.log(adminId, approve ? "AGENT_APPROVED" : "AGENT_REJECTED", "ai_agents", agentId,
                approve ? "Карточка «" + Values.str(agent, "title") + "» опубликована"
                        : "Отклонена: " + reason);
    }
}
