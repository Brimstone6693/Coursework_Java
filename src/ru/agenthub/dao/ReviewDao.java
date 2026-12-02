package ru.agenthub.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import ru.agenthub.db.Rows;
import ru.agenthub.entity.Enums;
import ru.agenthub.entity.Review;

/** Запросы к таблице reviews. */
public class ReviewDao {

    private static final String SELECT =
            "SELECT r.id, r.order_id, r.buyer_id, r.agent_id, r.rating, r.comment, r.status, "
            + "r.created_at, u.full_name AS buyer_name, a.title AS agent_title "
            + "FROM reviews r "
            + "JOIN users u ON u.id = r.buyer_id "
            + "JOIN ai_agents a ON a.id = r.agent_id ";

    public int insert(Connection connection, Review review) throws SQLException {
        String sql = "INSERT INTO reviews (order_id, buyer_id, agent_id, rating, comment, status) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, review.getOrderId());
            ps.setInt(2, review.getBuyerId());
            ps.setInt(3, review.getAgentId());
            ps.setInt(4, review.getRating());
            ps.setString(5, review.getComment());
            ps.setString(6, Rows.name(review.getStatus()));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        }
        throw new SQLException("БД не вернула id нового отзыва");
    }

    public Review findById(Connection connection, int id) throws SQLException {
        String sql = SELECT + "WHERE r.id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public boolean existsByOrder(Connection connection, int orderId) throws SQLException {
        String sql = "SELECT 1 FROM reviews WHERE order_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** Опубликованные отзывы для страницы агента. */
    public List<Review> findPublishedByAgent(Connection connection, int agentId) throws SQLException {
        String sql = SELECT + "WHERE r.agent_id = ? AND r.status = 'PUBLISHED' "
                + "ORDER BY r.created_at DESC";
        List<Review> result = new ArrayList<Review>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, agentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        }
        return result;
    }

    /** Очередь модерации отзывов (БП-7). */
    public List<Review> findByStatus(Connection connection, Enums.ReviewStatus status)
            throws SQLException {
        String sql = SELECT + "WHERE r.status = ? ORDER BY r.created_at";
        List<Review> result = new ArrayList<Review>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, Rows.name(status));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        }
        return result;
    }

    public void updateStatus(Connection connection, int reviewId, Enums.ReviewStatus status,
                             Integer moderatorId) throws SQLException {
        String sql = "UPDATE reviews SET status = ?, moderated_by = ?, moderated_at = NOW() "
                + "WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, Rows.name(status));
            if (moderatorId == null) {
                ps.setNull(2, java.sql.Types.INTEGER);
            } else {
                ps.setInt(2, moderatorId);
            }
            ps.setInt(3, reviewId);
            ps.executeUpdate();
        }
    }

    public int countByStatus(Connection connection, Enums.ReviewStatus status) throws SQLException {
        String sql = "SELECT COUNT(*) FROM reviews WHERE status = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, Rows.name(status));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private Review map(ResultSet rs) throws SQLException {
        Review review = new Review();
        review.setId(rs.getInt("id"));
        review.setOrderId(rs.getInt("order_id"));
        review.setBuyerId(rs.getInt("buyer_id"));
        review.setBuyerName(rs.getString("buyer_name"));
        review.setAgentId(rs.getInt("agent_id"));
        review.setAgentTitle(rs.getString("agent_title"));
        review.setRating(rs.getInt("rating"));
        review.setComment(rs.getString("comment"));
        review.setStatus(Rows.enumValue(rs, "status", Enums.ReviewStatus.class));
        review.setCreatedAt(Rows.dateTime(rs, "created_at"));
        return review;
    }
}
