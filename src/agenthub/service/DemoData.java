package agenthub.service;

import agenthub.db.Db;
import agenthub.db.Values;
import agenthub.web.Auth;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Демонстрационные данные.
 *
 * Создаются при первом запуске, если в каталоге нет карточек. Наличие
 * пользователей не мешает: их собственные аккаунты сохраняются, демо-учётки
 * добавляются только если их ещё нет.
 */
public final class DemoData {

    private DemoData() {
    }

    /** @return true, если данные были созданы */
    public static boolean seedIfEmpty() throws Exception {
        int agents = Values.num(Db.row("SELECT COUNT(*) AS c FROM ai_agents"), "c");
        if (agents > 0) {
            System.out.println("Демо-данные: карточки уже есть, наполнение пропущено");
            return false;
        }

        int adminId = ensureUser("admin@agenthub.ru", "admin123", "Администратор", "ADMIN");
        int sellerId = ensureUser("seller@agenthub.ru", "seller123", "Анна Смирнова", "SELLER");
        int labId = ensureUser("lab@agenthub.ru", "seller123", "ООО «НейроЛаб»", "SELLER");
        int buyerId = ensureUser("buyer@agenthub.ru", "buyer123", "Иван Петров", "BUYER");

        Db.update("UPDATE users SET seller_verification_status = 'APPROVED',"
                + " company = 'ИП Смирнова А. В.', inn = '770123456789' WHERE id = ?", sellerId);
        Map<String, Object> lab = Db.required("SELECT * FROM users WHERE id = ?", labId);
        if (lab.get("seller_verification_status") == null
                || "NOT_SUBMITTED".equals(Values.str(lab, "seller_verification_status"))) {
            Db.update("UPDATE users SET seller_verification_status = 'PENDING',"
                    + " company = 'ООО «НейроЛаб»', inn = '7709876543' WHERE id = ?", labId);
        }

        int lawyer = createAgent(sellerId, "Юрист-консультант",
                "Отвечает на вопросы по договорам, проверяет риски и готовит проекты "
                + "правовых документов со ссылками на нормы.", "Юристы", "SUBSCRIPTION", "4900");
        int analyst = createAgent(sellerId, "Аналитик маркетплейсов",
                "Собирает данные по нишам, считает юнит-экономику и формирует отчёт "
                + "с рекомендациями по ассортименту.", "Аналитика", "ONE_TIME", "12900");
        int copywriter = createAgent(sellerId, "Копирайтер для лендингов",
                "Генерирует тексты для посадочных страниц по брифу, учитывает tone of voice "
                + "и структуру AIDA.", "Маркетинг", "PER_REQUEST", "290");
        int hr = createAgent(sellerId, "HR-ассистент по подбору",
                "Разбирает резюме, сопоставляет с вакансией, готовит вопросы для интервью "
                + "и краткое саммари по кандидату.", "HR", "SUBSCRIPTION", "3900");
        int translator = createAgent(sellerId, "Переводчик документов",
                "Переводит юридические и технические тексты, сохраняя терминологию.",
                "Переводы", "PER_REQUEST", "120");

        approveAgent(lawyer, adminId);
        approveAgent(analyst, adminId);
        approveAgent(copywriter, adminId);
        approveAgent(hr, adminId);
        Db.update("UPDATE ai_agents SET moderation_status = 'REJECTED', is_published = 0,"
                + " moderation_comment = 'В описании нет сведений о языках и ограничениях'"
                + " WHERE id = ?", translator);

        // карточка остаётся в очереди модерации
        createAgent(sellerId, "Бухгалтер-помощник",
                "Помогает с проводками, готовит справки и напоминает о сроках отчётности.",
                "Финансы", "SUBSCRIPTION", "5500");

        // завершённый заказ с опубликованным отзывом
        int order1 = createOrder(buyerId, hr);
        payOrder(order1);
        Db.update("UPDATE orders SET status = 'COMPLETED' WHERE id = ?", order1);
        int review1 = Db.insert("INSERT INTO reviews (order_id, buyer_id, agent_id, rating,"
                        + " comment, status) VALUES (?, ?, ?, 5, ?, 'PENDING')",
                order1, buyerId, hr,
                "Отлично отсеивает нерелевантные резюме, экономит около двух часов в день.");
        Db.update("UPDATE reviews SET status = 'PUBLISHED', moderated_by = ?, moderated_at = ?"
                + " WHERE id = ?", adminId, LocalDateTime.now(), review1);
        Db.update("UPDATE ai_agents SET rating_avg = (SELECT ROUND(AVG(rating),2) FROM reviews"
                + " WHERE agent_id = ? AND status = 'PUBLISHED') WHERE id = ?", hr, hr);

        // активная подписка
        payOrder(createOrder(buyerId, lawyer));

        // завершённый заказ без отзыва: на нём видно кнопку «Оставить отзыв»
        int order3 = createOrder(buyerId, copywriter);
        payOrder(order3);
        Db.update("UPDATE orders SET status = 'COMPLETED' WHERE id = ?", order3);

        // неоплаченный заказ
        createOrder(buyerId, analyst);

        // отзыв, ожидающий модерации
        int order5 = createOrder(buyerId, analyst);
        payOrder(order5);
        Db.update("UPDATE orders SET status = 'COMPLETED' WHERE id = ?", order5);
        Db.insert("INSERT INTO reviews (order_id, buyer_id, agent_id, rating, comment, status)"
                        + " VALUES (?, ?, ?, 4, ?, 'PENDING')", order5, buyerId, analyst,
                "Отчёт полезный, но хотелось бы больше данных по конкурентам.");

        System.out.println("Демо-данные созданы");
        return true;
    }

    private static int ensureUser(String email, String password, String name, String role)
            throws Exception {
        Map<String, Object> existing = Db.row("SELECT * FROM users WHERE email = ?", email);
        if (existing != null) {
            return Values.num(existing, "id");
        }
        return Db.insert("INSERT INTO users (email, password_hash, role,"
                        + " seller_verification_status, full_name) VALUES (?, ?, ?, ?, ?)",
                email, Auth.hashPassword(password), role,
                "SELLER".equals(role) ? "NOT_SUBMITTED" : null, name);
    }

    private static int createAgent(int sellerId, String title, String description,
                                   String category, String priceModel, String price)
            throws Exception {
        return Db.insert("INSERT INTO ai_agents (seller_id, title, description, category,"
                        + " price_model, price, moderation_status, is_published)"
                        + " VALUES (?, ?, ?, ?, ?, ?, 'PENDING', 0)",
                sellerId, title, description, category, priceModel, new BigDecimal(price));
    }

    private static void approveAgent(int agentId, int adminId) throws Exception {
        Db.update("UPDATE ai_agents SET moderation_status = 'APPROVED', is_published = 1,"
                        + " moderated_by = ?, moderated_at = ? WHERE id = ?",
                adminId, LocalDateTime.now(), agentId);
    }

    private static int createOrder(int buyerId, int agentId) throws Exception {
        Map<String, Object> agent = Db.required("SELECT * FROM ai_agents WHERE id = ?", agentId);
        String type = "SUBSCRIPTION".equals(Values.str(agent, "price_model"))
                ? "SUBSCRIPTION" : "ONE_TIME";
        return Db.insert("INSERT INTO orders (buyer_id, agent_id, order_type, amount, status)"
                        + " VALUES (?, ?, ?, ?, 'AWAITING_PAYMENT')",
                buyerId, agentId, type, Values.dec(agent, "price"));
    }

    private static void payOrder(int orderId) throws Exception {
        Map<String, Object> order = Db.required("SELECT * FROM orders WHERE id = ?", orderId);
        LocalDateTime expiresAt = "SUBSCRIPTION".equals(Values.str(order, "order_type"))
                ? LocalDateTime.now().plusDays(30) : null;
        Db.update("UPDATE orders SET status = 'ACTIVE', payment_id = ?, paid_at = ?,"
                        + " access_granted_at = ?, expires_at = ? WHERE id = ?",
                "PAY-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT),
                LocalDateTime.now(), LocalDateTime.now(), expiresAt, orderId);
    }
}
