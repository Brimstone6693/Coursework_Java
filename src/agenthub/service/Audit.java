package agenthub.service;

import agenthub.db.Db;
import agenthub.web.Web;

/**
 * Журнал действий (таблица audit_log).
 * Каждый бизнес-процесс пишет сюда, кто и когда изменил статус — это делает
 * автоматизацию проверяемой.
 */
public final class Audit {

    private Audit() {
    }

    public static void log(Integer actorId, String action, String entityType, Integer entityId,
                           String details) throws Exception {
        Db.insert("INSERT INTO audit_log (actor_id, action, entity_type, entity_id, details)"
                        + " VALUES (?, ?, ?, ?, ?)",
                actorId, action, entityType, entityId, Web.shorten(details, 500));
    }
}
