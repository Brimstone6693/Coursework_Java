package ru.agenthub.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import ru.agenthub.db.Rows;
import ru.agenthub.entity.Enums;
import ru.agenthub.entity.SandboxSession;

/** Запросы к таблице sandbox_sessions. */
public class SandboxDao {

    private static final String SELECT =
            "SELECT s.id, s.user_id, s.agent_id, s.started_at, s.expires_at, s.status, "
            + "s.requests_count, s.max_requests, s.last_request_at, s.closed_reason, "
            + "a.title AS agent_title, a.category AS agent_category "
            + "FROM sandbox_sessions s JOIN ai_agents a ON a.id = s.agent_id ";

    public int insert(Connection connection, SandboxSession session) throws SQLException {
        String sql = "INSERT INTO sandbox_sessions (user_id, agent_id, started_at, expires_at, "
                + "status, requests_count, max_requests) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, session.getUserId());
            ps.setInt(2, session.getAgentId());
            Rows.setDateTime(ps, 3, session.getStartedAt());
            Rows.setDateTime(ps, 4, session.getExpiresAt());
            ps.setString(5, Rows.name(session.getStatus()));
            ps.setInt(6, session.getRequestsCount());
            ps.setInt(7, session.getMaxRequests());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        }
        throw new SQLException("БД не вернула id новой сессии");
    }

    public SandboxSession findById(Connection connection, int id) throws SQLException {
        String sql = SELECT + "WHERE s.id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /** Активная сессия пользователя по конкретному агенту (её можно переиспользовать). */
    public SandboxSession findActive(Connection connection, int userId, int agentId)
            throws SQLException {
        String sql = SELECT + "WHERE s.user_id = ? AND s.agent_id = ? AND s.status = 'ACTIVE' "
                + "ORDER BY s.id DESC LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, agentId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /** Все сессии пользователя — для истории на странице песочницы. */
    public List<SandboxSession> findByUser(Connection connection, int userId) throws SQLException {
        String sql = SELECT + "WHERE s.user_id = ? ORDER BY s.id DESC LIMIT 10";
        List<SandboxSession> result = new ArrayList<SandboxSession>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        }
        return result;
    }

    /** Учитывает запрос к агенту: счётчик +1 (БП-5). */
    public void incrementRequests(Connection connection, int sessionId) throws SQLException {
        String sql = "UPDATE sandbox_sessions SET requests_count = requests_count + 1, "
                + "last_request_at = NOW() WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, sessionId);
            ps.executeUpdate();
        }
    }

    public void close(Connection connection, int sessionId, Enums.SandboxStatus status,
                      String reason) throws SQLException {
        String sql = "UPDATE sandbox_sessions SET status = ?, closed_reason = ? WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, Rows.name(status));
            ps.setString(2, reason);
            ps.setInt(3, sessionId);
            ps.executeUpdate();
        }
    }

    /**
     * Закрывает все просроченные сессии (БП-5, автоматическая задача).
     * Возвращает число закрытых сессий.
     */
    public int closeExpired(Connection connection, LocalDateTime now) throws SQLException {
        String sql = "UPDATE sandbox_sessions SET status = 'EXPIRED', closed_reason = 'time_limit' "
                + "WHERE status = 'ACTIVE' AND expires_at < ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            Rows.setDateTime(ps, 1, now);
            return ps.executeUpdate();
        }
    }

    public int countActiveByUser(Connection connection, int userId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM sandbox_sessions WHERE user_id = ? AND status = 'ACTIVE'";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private SandboxSession map(ResultSet rs) throws SQLException {
        SandboxSession session = new SandboxSession();
        session.setId(rs.getInt("id"));
        session.setUserId(rs.getInt("user_id"));
        session.setAgentId(rs.getInt("agent_id"));
        session.setStartedAt(Rows.dateTime(rs, "started_at"));
        session.setExpiresAt(Rows.dateTime(rs, "expires_at"));
        session.setStatus(Rows.enumValue(rs, "status", Enums.SandboxStatus.class));
        session.setRequestsCount(rs.getInt("requests_count"));
        session.setMaxRequests(rs.getInt("max_requests"));
        session.setLastRequestAt(Rows.dateTime(rs, "last_request_at"));
        session.setClosedReason(rs.getString("closed_reason"));
        session.setAgentTitle(rs.getString("agent_title"));
        session.setAgentCategory(rs.getString("agent_category"));
        return session;
    }
}
