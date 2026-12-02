package ru.agenthub.service;

import java.sql.Connection;
import java.sql.SQLException;
import ru.agenthub.dao.AuditDao;
import ru.agenthub.entity.AuditRecord;

/**
 * Журнал действий. Каждый бизнес-процесс оставляет след: кто изменил статус,
 * когда и с какой формулировкой. Это делает автоматизацию проверяемой.
 */
public final class Audit {

    private static final AuditDao DAO = new AuditDao();

    private Audit() {
    }

    /** Запись в рамках уже открытой транзакции. */
    public static void write(Connection connection, Integer actorId, String action,
                             String entityType, Integer entityId, String details)
            throws SQLException {
        AuditRecord record = new AuditRecord();
        record.setActorId(actorId);
        record.setAction(action);
        record.setEntityType(entityType);
        record.setEntityId(entityId);
        record.setDetails(details);
        DAO.insert(connection, record);
    }
}
