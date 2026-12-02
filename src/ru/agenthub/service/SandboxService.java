package ru.agenthub.service;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import ru.agenthub.dao.AgentDao;
import ru.agenthub.dao.SandboxDao;
import ru.agenthub.db.Db;
import ru.agenthub.entity.Agent;
import ru.agenthub.entity.Enums;
import ru.agenthub.entity.SandboxSession;
import ru.agenthub.util.AppException;
import ru.agenthub.util.Validators;

/**
 * БП-5. Тестирование агента в песочнице.
 *
 * Сессия живёт ограниченное время и выдерживает ограниченное число запросов.
 * По исчерпании любого лимита сессия закрывается автоматически, а просроченные
 * сессии закрывает фоновая задача.
 */
public class SandboxService {

    /** Сколько живёт сессия. */
    public static final int SESSION_MINUTES = 15;
    /** Сколько запросов можно сделать за сессию. */
    public static final int MAX_REQUESTS = 6;

    private final SandboxDao sessions = new SandboxDao();
    private final AgentDao agents = new AgentDao();

    /**
     * Открывает сессию или возвращает уже действующую.
     * Просроченная или исчерпанная сессия закрывается и создаётся заново.
     */
    public SandboxSession open(int userId, int agentId) throws AppException, SQLException {
        return Db.tx(connection -> {
            Agent agent = agents.findById(connection, agentId);
            if (agent == null || agent.getModerationStatus() != Enums.ModerationStatus.APPROVED
                    || !agent.isPublished()) {
                throw new AppException("Агент недоступен для тестирования");
            }

            SandboxSession existing = sessions.findActive(connection, userId, agentId);
            if (existing != null) {
                if (existing.isTimeExpired()) {
                    sessions.close(connection, existing.getId(), Enums.SandboxStatus.EXPIRED,
                            "time_limit");
                } else if (existing.isLimitReached()) {
                    sessions.close(connection, existing.getId(), Enums.SandboxStatus.CLOSED,
                            "request_limit");
                } else {
                    return existing;   // продолжаем начатую сессию
                }
            }

            LocalDateTime started = LocalDateTime.now();
            SandboxSession session = new SandboxSession();
            session.setUserId(userId);
            session.setAgentId(agentId);
            session.setStartedAt(started);
            session.setExpiresAt(started.plusMinutes(SESSION_MINUTES));
            session.setStatus(Enums.SandboxStatus.ACTIVE);
            session.setRequestsCount(0);
            session.setMaxRequests(MAX_REQUESTS);

            int id = sessions.insert(connection, session);
            session.setId(id);
            Audit.write(connection, userId, "SANDBOX_STARTED", "sandbox_sessions", id,
                    "Сессия по агенту #" + agentId + " до " + session.getExpiresAt());
            return session;
        });
    }

    public SandboxSession find(int sessionId, int userId) throws AppException, SQLException {
        SandboxSession session = Db.read(connection -> sessions.findById(connection, sessionId));
        if (session == null) {
            throw new AppException("Сессия не найдена");
        }
        if (session.getUserId() != userId) {
            throw new AppException("Сессия принадлежит другому пользователю");
        }
        return session;
    }

    /** Последняя сессия пользователя — чтобы вернуться на страницу песочницы. */
    public SandboxSession latestForUser(int userId) throws SQLException {
        List<SandboxSession> list = Db.read(connection -> sessions.findByUser(connection, userId));
        return list.isEmpty() ? null : list.get(0);
    }

    /**
     * Обрабатывает сообщение пользователя.
     * Возвращает ответ «агента»; состояние сессии после вызова можно перечитать.
     */
    public String send(int sessionId, int userId, String message)
            throws AppException, SQLException {
        String text = Validators.text(message, "Сообщение", 1000);

        return Db.tx(connection -> {
            SandboxSession session = sessions.findById(connection, sessionId);
            if (session == null) {
                throw new AppException("Сессия не найдена");
            }
            if (session.getUserId() != userId) {
                throw new AppException("Сессия принадлежит другому пользователю");
            }
            if (session.getStatus() != Enums.SandboxStatus.ACTIVE) {
                throw new AppException("Сессия закрыта: " + session.getClosedReasonText());
            }

            LocalDateTime now = LocalDateTime.now();
            if (now.isAfter(session.getExpiresAt())) {
                sessions.close(connection, sessionId, Enums.SandboxStatus.EXPIRED, "time_limit");
                throw new AppException("Время сессии истекло — начните новую");
            }
            if (session.isLimitReached()) {
                sessions.close(connection, sessionId, Enums.SandboxStatus.CLOSED, "request_limit");
                throw new AppException("Лимит запросов исчерпан — начните новую сессию");
            }

            sessions.incrementRequests(connection, sessionId);
            Audit.write(connection, userId, "SANDBOX_REQUEST", "sandbox_sessions", sessionId,
                    "Запрос #" + (session.getRequestsCount() + 1) + ": "
                            + (text.length() > 120 ? text.substring(0, 120) + "…" : text));

            Agent agent = agents.findById(connection, session.getAgentId());
            String reply = responder(agent, text);

            if (session.getRequestsCount() + 1 >= session.getMaxRequests()) {
                sessions.close(connection, sessionId, Enums.SandboxStatus.CLOSED, "request_limit");
                reply = reply + "\n\nЭто был последний запрос в тестовой сессии. "
                        + "Чтобы продолжить, оформите доступ к агенту.";
                Audit.write(connection, userId, "SANDBOX_CLOSED", "sandbox_sessions", sessionId,
                        "Лимит запросов исчерпан");
            }
            return reply;
        });
    }

    /** Пользователь завершает сессию сам. */
    public void closeByUser(int sessionId, int userId) throws AppException, SQLException {
        Db.tx(connection -> {
            SandboxSession session = sessions.findById(connection, sessionId);
            if (session == null || session.getUserId() != userId) {
                throw new AppException("Сессия не найдена");
            }
            if (session.getStatus() == Enums.SandboxStatus.ACTIVE) {
                sessions.close(connection, sessionId, Enums.SandboxStatus.CLOSED, "user_closed");
                Audit.write(connection, userId, "SANDBOX_CLOSED", "sandbox_sessions", sessionId,
                        "Сессия завершена пользователем");
            }
            return null;
        });
    }

    /**
     * Закрывает просроченные сессии. Вызывается планировщиком каждую минуту,
     * поэтому лимит соблюдается даже если пользователь закрыл браузер.
     */
    public int closeExpired() throws SQLException {
        return Db.tx(connection -> {
            int closed = sessions.closeExpired(connection, LocalDateTime.now());
            if (closed > 0) {
                Audit.write(connection, null, "SANDBOX_EXPIRED_BATCH", "sandbox_sessions", null,
                        "Автоматически закрыто сессий: " + closed);
            }
            return closed;
        });
    }

    /**
     * Демонстрационный «движок» агента: отвечает по ключевым словам.
     * Место, куда подключается реальная модель, — единственный метод.
     */
    private String responder(Agent agent, String message) {
        String lower = message.toLowerCase();
        String title = agent == null ? "агент" : agent.getTitle();

        if (lower.contains("цен") || lower.contains("стоим") || lower.contains("тариф")) {
            return "Стоимость указана в карточке. Подписка включает неограниченные запросы, "
                    + "разовая покупка — доступ без ограничения по числу обращений. "
                    + "Оплата проходит через единый биллинг, доступ выдаётся сразу.";
        }
        if (lower.contains("интеграц") || lower.contains("api") || lower.contains("подключ")) {
            return "Доступ выдаётся по REST: POST /api/invoke с токеном заказа. "
                    + "Токен появится в разделе «Мои заказы» сразу после оплаты.";
        }
        if (lower.contains("данн") || lower.contains("безопас") || lower.contains("конфиденц")) {
            return "Данные обрабатываются в изолированном контуре, не используются для обучения "
                    + "моделей и удаляются по истечении срока хранения.";
        }
        if (lower.contains("отзыв") || lower.contains("рейтинг")) {
            return "Отзыв можно оставить после завершения заказа. Он проходит модерацию, "
                    + "после публикации средний рейтинг пересчитывается автоматически.";
        }
        if (lower.contains("договор") || lower.contains("суд") || lower.contains("закон")) {
            return "Опишите ситуацию или пришлите текст. Я выделю риски, дам ссылки на нормы "
                    + "и предложу формулировки для правок.";
        }
        if (lower.contains("резюме") || lower.contains("кандидат") || lower.contains("ваканс")) {
            return "Пришлите резюме и требования вакансии — сопоставлю навыки, отмечу пробелы "
                    + "и подготовлю вопросы для интервью.";
        }
        return "Принял задачу. Это демо-сессия «" + title + "»: в рабочем режиме здесь будет ответ "
                + "модели с учётом контекста диалога и подключённых данных.";
    }
}
