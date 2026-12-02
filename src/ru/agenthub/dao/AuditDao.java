package ru.agenthub.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import ru.agenthub.db.Rows;
import ru.agenthub.entity.AuditRecord;

/** Запросы к таблице audit_log. */
public class AuditDao {

    public void insert(Connection connection, AuditRecord record) throws SQLException {
        String sql = "INSERT INTO audit_log (actor_id, action, entity_type, entity_id, details) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            if (record.getActorId() == null) {
                ps.setNull(1, java.sql.Types.INTEGER);
            } else {
                ps.setInt(1, record.getActorId().intValue());
            }
            ps.setString(2, record.getAction());
            ps.setString(3, record.getEntityType());
            if (record.getEntityId() == null) {
                ps.setNull(4, java.sql.Types.INTEGER);
            } else {
                ps.setInt(4, record.getEntityId().intValue());
            }
            ps.setString(5, record.getDetails());
            ps.executeUpdate();
        }
    }

    /** Последние действия для админ-панели. */
    public List<AuditRecord> recent(Connection connection, int limit) throws SQLException {
        String sql = "SELECT l.id, l.actor_id, l.action, l.entity_type, l.entity_id, l.details, "
                + "l.created_at, u.full_name AS actor_name "
                + "FROM audit_log l LEFT JOIN users u ON u.id = l.actor_id "
                + "ORDER BY l.id DESC LIMIT ?";
        List<AuditRecord> result = new ArrayList<AuditRecord>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        }
        return result;
    }

    public int countByAction(Connection connection, String action) throws SQLException {
        String sql = "SELECT COUNT(*) FROM audit_log WHERE action = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, action);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private AuditRecord map(ResultSet rs) throws SQLException {
        AuditRecord record = new AuditRecord();
        record.setId(rs.getInt("id"));
        int actorId = rs.getInt("actor_id");
        record.setActorId(rs.wasNull() ? null : Integer.valueOf(actorId));
        record.setActorName(rs.getString("actor_name"));
        record.setAction(rs.getString("action"));
        record.setEntityType(rs.getString("entity_type"));
        int entityId = rs.getInt("entity_id");
        record.setEntityId(rs.wasNull() ? null : Integer.valueOf(entityId));
        record.setDetails(rs.getString("details"));
        record.setCreatedAt(Rows.dateTime(rs, "created_at"));
        return record;
    }
}
