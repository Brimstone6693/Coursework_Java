package agenthub.service;

import agenthub.db.Db;
import agenthub.db.Values;
import agenthub.util.AppException;
import agenthub.web.Auth;
import agenthub.web.Html;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * БП-2 и БП-3 со стороны продавца: заявка на верификацию, создание карточки,
 * повторная отправка отклонённой карточки на модерацию.
 */
public final class SellerService {

    private SellerService() {
    }

    /** Заявка на верификацию: NOT_SUBMITTED / REJECTED -> PENDING. */
    public static void submitVerification(int sellerId, String company, String inn)
            throws Exception {
        String companyValue = company == null ? "" : company.trim();
        String innValue = inn == null ? "" : inn.trim();
        if (companyValue.isEmpty() || !innValue.matches("\\d{10}|\\d{12}")) {
            throw new AppException("Укажите компанию и ИНН (10 или 12 цифр)");
        }

        Map<String, Object> seller = Db.row("SELECT * FROM users WHERE id = ?", sellerId);
        String status = Values.str(seller, "seller_verification_status");
        if ("APPROVED".equals(status)) {
            throw new AppException("Верификация уже пройдена");
        }
        if ("PENDING".equals(status)) {
            throw new AppException("Заявка уже находится на проверке");
        }

        Db.update("UPDATE users SET seller_verification_status = 'PENDING',"
                + " company = ?, inn = ? WHERE id = ?", companyValue, innValue, sellerId);
        Audit.log(sellerId, "SELLER_VERIFICATION_SUBMITTED", "users", sellerId,
                "Заявка: " + companyValue + ", ИНН " + innValue);
    }

    /** Создание карточки: сразу уходит на модерацию. Нужна верификация. */
    public static int createAgent(Map<String, Object> user, String title, String description,
                                  String category, String priceModel, String price)
            throws Exception {
        if (!Auth.isVerifiedSeller(user)) {
            throw new AppException("Сначала пройдите верификацию продавца");
        }
        String titleValue = title == null ? "" : title.trim();
        String descriptionValue = description == null ? "" : description.trim();
        String categoryValue = category == null ? "" : category.trim();
        if (titleValue.isEmpty() || descriptionValue.isEmpty() || categoryValue.isEmpty()) {
            throw new AppException("Заполните название, описание и категорию");
        }
        BigDecimal priceValue;
        try {
            priceValue = new BigDecimal(price == null ? "" : price.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new AppException("Цена должна быть числом");
        }
        if (priceValue.compareTo(BigDecimal.ZERO) < 0) {
            throw new AppException("Цена не может быть отрицательной");
        }

        int sellerId = Values.num(user, "id");
        int agentId = Db.insert("INSERT INTO ai_agents (seller_id, title, description, category,"
                        + " price_model, price, moderation_status, is_published)"
                        + " VALUES (?, ?, ?, ?, ?, ?, 'PENDING', 0)",
                sellerId, titleValue, descriptionValue, categoryValue,
                Html.validPriceModel(priceModel), priceValue);
        Audit.log(sellerId, "AGENT_CREATED", "ai_agents", agentId,
                "Карточка «" + titleValue + "» отправлена на модерацию");
        return agentId;
    }

    /** Повторная отправка отклонённой карточки. */
    public static void submitAgent(Map<String, Object> user, int agentId) throws Exception {
        int sellerId = Values.num(user, "id");
        Map<String, Object> agent = Db.row("SELECT * FROM ai_agents WHERE id = ?", agentId);
        if (agent == null || Values.num(agent, "seller_id") != sellerId) {
            throw new AppException("Карточка не найдена");
        }
        String status = Values.str(agent, "moderation_status");
        if ("PENDING".equals(status)) {
            throw new AppException("Карточка уже на модерации");
        }
        if ("APPROVED".equals(status)) {
            throw new AppException("Карточка уже одобрена");
        }

        Db.update("UPDATE ai_agents SET moderation_status = 'PENDING',"
                + " moderation_comment = NULL, is_published = 0 WHERE id = ?", agentId);
        Audit.log(sellerId, "AGENT_SUBMITTED", "ai_agents", agentId,
                "Карточка отправлена на модерацию повторно");
    }

    public static List<Map<String, Object>> agents(int sellerId) throws Exception {
        return Db.rows("SELECT * FROM ai_agents WHERE seller_id = ? ORDER BY created_at DESC",
                sellerId);
    }

    /** Выручка продавца по оплаченным заказам. */
    public static BigDecimal revenue(int sellerId) throws Exception {
        return Values.dec(Db.row("SELECT COALESCE(SUM(o.amount),0) AS total FROM orders o"
                + " JOIN ai_agents a ON a.id = o.agent_id"
                + " WHERE a.seller_id = ? AND o.status IN ('PAID','ACTIVE','COMPLETED')",
                sellerId), "total");
    }
}
