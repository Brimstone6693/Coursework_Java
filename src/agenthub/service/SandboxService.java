package agenthub.service;

import agenthub.Config;
import agenthub.db.Db;
import agenthub.db.Values;
import agenthub.util.AppException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * БП-5. Песочница: тестовые сессии агента.
 *
 * У сессии два независимых лимита — время и число запросов. По исчерпании
 * любого сессия закрывается, а просроченные закрывает фоновая задача
 * (см. App.scheduleSandboxCleanup). Переписка хранится в памяти процесса.
 */
public final class SandboxService {

    /** id сессии -> список пар [кто, текст]. */
    private static final Map<Integer, List<String[]>> CHAT =
            new ConcurrentHashMap<Integer, List<String[]>>();

    private SandboxService() {
    }

    /** Открывает сессию или возвращает уже действующую. */
    public static Map<String, Object> open(int userId, int agentId) throws Exception {
        Map<String, Object> agent = Db.row(
                "SELECT * FROM ai_agents WHERE id = ? AND moderation_status = 'APPROVED'"
                + " AND is_published = 1", agentId);
        if (agent == null) {
            throw new AppException("Агент недоступен для тестирования");
        }

        Map<String, Object> active = Db.row(
                "SELECT * FROM sandbox_sessions WHERE user_id = ? AND agent_id = ?"
                + " AND status = 'ACTIVE' ORDER BY id DESC LIMIT 1", userId, agentId);
        if (active != null && remainSeconds(active) > 0
                && Values.num(active, "requests_count") < Values.num(active, "max_requests")) {
            return active;
        }
        if (active != null) {
            Db.update("UPDATE sandbox_sessions SET status = 'EXPIRED',"
                    + " closed_reason = 'time_limit' WHERE id = ?", Values.num(active, "id"));
        }

        LocalDateTime now = LocalDateTime.now();
        int id = Db.insert("INSERT INTO sandbox_sessions (user_id, agent_id, started_at,"
                        + " expires_at, status, requests_count, max_requests)"
                        + " VALUES (?, ?, ?, ?, 'ACTIVE', 0, ?)",
                userId, agentId, now, now.plusMinutes(Config.SANDBOX_MINUTES),
                Config.SANDBOX_REQUESTS);
        Audit.log(userId, "SANDBOX_STARTED", "sandbox_sessions", id,
                "Сессия по агенту #" + agentId);
        return Db.required("SELECT * FROM sandbox_sessions WHERE id = ?", id);
    }

    public static Map<String, Object> find(int sessionId, int userId) throws Exception {
        return Db.row("SELECT * FROM sandbox_sessions WHERE id = ? AND user_id = ?",
                sessionId, userId);
    }

    /** Обрабатывает сообщение и возвращает ответ агента. */
    public static String send(Map<String, Object> session, int userId, String message)
            throws Exception {
        if (!"ACTIVE".equals(Values.str(session, "status"))) {
            throw new AppException("Сессия уже закрыта");
        }
        if (remainSeconds(session) <= 0) {
            Db.update("UPDATE sandbox_sessions SET status = 'EXPIRED',"
                    + " closed_reason = 'time_limit' WHERE id = ?", Values.num(session, "id"));
            throw new AppException("Время сессии истекло — начните новую");
        }
        String text = message == null ? "" : message.trim();
        if (text.isEmpty()) {
            throw new AppException("Введите сообщение");
        }

        int sessionId = Values.num(session, "id");
        Map<String, Object> agent = Db.row("SELECT * FROM ai_agents WHERE id = ?",
                Values.num(session, "agent_id"));
        String reply = responder(agent, text);

        List<String[]> chat = CHAT.computeIfAbsent(sessionId, key -> new ArrayList<String[]>());
        synchronized (chat) {
            chat.add(new String[]{"me", text});
            chat.add(new String[]{"bot", reply});
        }

        int requests = Values.num(session, "requests_count") + 1;
        Db.update("UPDATE sandbox_sessions SET requests_count = ?, last_request_at = ?"
                + " WHERE id = ?", requests, LocalDateTime.now(), sessionId);
        Audit.log(userId, "SANDBOX_REQUEST", "sandbox_sessions", sessionId,
                "Запрос #" + requests + ": " + text);

        if (requests >= Values.num(session, "max_requests")) {
            Db.update("UPDATE sandbox_sessions SET status = 'CLOSED',"
                    + " closed_reason = 'request_limit' WHERE id = ?", sessionId);
            return reply;
        }
        return reply;
    }

    public static void closeByUser(int sessionId) throws Exception {
        Db.update("UPDATE sandbox_sessions SET status = 'CLOSED',"
                + " closed_reason = 'user_closed' WHERE id = ? AND status = 'ACTIVE'", sessionId);
    }

    public static List<String[]> chat(int sessionId) {
        List<String[]> chat = CHAT.get(sessionId);
        return chat == null ? new ArrayList<String[]>() : chat;
    }

    /** Закрывает все просроченные сессии. Возвращает число закрытых. */
    public static int closeExpired() throws Exception {
        int closed = Db.update("UPDATE sandbox_sessions SET status = 'EXPIRED',"
                        + " closed_reason = 'time_limit' WHERE status = 'ACTIVE'"
                        + " AND expires_at < ?", LocalDateTime.now());
        if (closed > 0) {
            Audit.log(null, "SANDBOX_EXPIRED", "sandbox_sessions", null,
                    "Автоматически закрыто сессий: " + closed);
        }
        return closed;
    }

    public static long remainSeconds(Map<String, Object> session) {
        LocalDateTime expires = Values.date(session, "expires_at");
        return expires == null ? 0
                : Math.max(0, Duration.between(LocalDateTime.now(), expires).getSeconds());
    }

    public static String remainText(Map<String, Object> session) {
        long seconds = remainSeconds(session);
        return String.format("%02d:%02d", Long.valueOf(seconds / 60), Long.valueOf(seconds % 60));
    }

    public static String closedReasonText(String reason) {
        if ("request_limit".equals(reason)) {
            return "исчерпан лимит запросов";
        }
        if ("time_limit".equals(reason)) {
            return "истекло время сессии";
        }
        if ("user_closed".equals(reason)) {
            return "закрыта пользователем";
        }
        return reason == null || reason.isEmpty() ? "не указана" : reason;
    }

    /** Демонстрационный «движок» агента: ответы по ключевым словам. */
    private static String responder(Map<String, Object> agent, String message) {
        String text = message.toLowerCase(Locale.ROOT);
        if (text.contains("цен") || text.contains("стоим") || text.contains("тариф")) {
            return "Стоимость указана в карточке: подписка даёт неограниченные запросы, "
                    + "разовая покупка — доступ без ограничения по числу обращений.";
        }
        if (text.contains("api") || text.contains("интеграц") || text.contains("подключ")) {
            return "Доступ выдаётся после оплаты: заказ становится активным, "
                    + "токен появляется в разделе «Мои заказы».";
        }
        if (text.contains("отзыв") || text.contains("рейтинг")) {
            return "Отзыв оставляют после завершения заказа. Он проходит модерацию, "
                    + "после публикации рейтинг пересчитывается автоматически.";
        }
        if (text.contains("договор") || text.contains("суд") || text.contains("закон")) {
            return "Опишите ситуацию: выделю риски, дам ссылки на нормы и предложу формулировки.";
        }
        if (text.contains("резюме") || text.contains("кандидат") || text.contains("ваканс")) {
            return "Пришлите резюме и требования вакансии — сопоставлю навыки и подготовлю вопросы.";
        }
        return "Принял задачу. В демо-режиме отвечаю по шаблону: в рабочем варианте здесь "
                + "был бы ответ модели по карточке «" + Values.str(agent, "title") + "».";
    }
}
