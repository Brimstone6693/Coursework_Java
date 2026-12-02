package ru.agenthub.dao;

import java.math.BigDecimal;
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
import ru.agenthub.entity.Order;

/** Запросы к таблице orders. */
public class OrderDao {

    private static final String SELECT =
            "SELECT o.id, o.buyer_id, o.agent_id, o.order_type, o.amount, o.status, o.payment_id, "
            + "o.paid_at, o.access_granted_at, o.expires_at, o.created_at, "
            + "a.title AS agent_title, u.full_name AS buyer_name, "
            + "rv.id AS review_id "
            + "FROM orders o "
            + "JOIN ai_agents a ON a.id = o.agent_id "
            + "JOIN users u ON u.id = o.buyer_id "
            + "LEFT JOIN reviews rv ON rv.order_id = o.id ";

    public int insert(Connection connection, Order order) throws SQLException {
        String sql = "INSERT INTO orders (buyer_id, agent_id, order_type, amount, status) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, order.getBuyerId());
            ps.setInt(2, order.getAgentId());
            ps.setString(3, Rows.name(order.getOrderType()));
            ps.setBigDecimal(4, order.getAmount());
            ps.setString(5, Rows.name(order.getStatus()));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        }
        throw new SQLException("БД не вернула id нового заказа");
    }

    public Order findById(Connection connection, int id) throws SQLException {
        String sql = SELECT + "WHERE o.id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /** Заказы покупателя вместе со статусом отзыва по каждому. */
    public List<Order> findByBuyer(Connection connection, int buyerId) throws SQLException {
        String sql = SELECT + "WHERE o.buyer_id = ? ORDER BY o.created_at DESC, o.id DESC";
        List<Order> result = new ArrayList<Order>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, buyerId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        }
        return result;
    }

    /** Неоплаченный заказ того же покупателя на того же агента (чтобы не плодить дубли). */
    public Order findAwaiting(Connection connection, int buyerId, int agentId) throws SQLException {
        String sql = SELECT + "WHERE o.buyer_id = ? AND o.agent_id = ? "
                + "AND o.status IN ('CREATED','AWAITING_PAYMENT') ORDER BY o.id DESC LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, buyerId);
            ps.setInt(2, agentId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /** Активация заказа после успешной оплаты (БП-6). */
    public void markActive(Connection connection, int orderId, String paymentId,
                           LocalDateTime expiresAt) throws SQLException {
        String sql = "UPDATE orders SET status = 'ACTIVE', payment_id = ?, paid_at = NOW(), "
                + "access_granted_at = NOW(), expires_at = ?, updated_at = NOW() WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, paymentId);
            Rows.setDateTime(ps, 2, expiresAt);
            ps.setInt(3, orderId);
            ps.executeUpdate();
        }
    }

    public void updateStatus(Connection connection, int orderId, Enums.OrderStatus status)
            throws SQLException {
        String sql = "UPDATE orders SET status = ?, updated_at = NOW() WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, Rows.name(status));
            ps.setInt(2, orderId);
            ps.executeUpdate();
        }
    }

    /** Выручка продавца: сумма оплаченных заказов по его агентам. */
    public BigDecimal revenueBySeller(Connection connection, int sellerId) throws SQLException {
        String sql = "SELECT COALESCE(SUM(o.amount), 0) FROM orders o "
                + "JOIN ai_agents a ON a.id = o.agent_id "
                + "WHERE a.seller_id = ? AND o.status IN ('PAID','ACTIVE','COMPLETED')";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, sellerId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getBigDecimal(1) : BigDecimal.ZERO;
            }
        }
    }

    public int countByBuyerAndStatus(Connection connection, int buyerId, Enums.OrderStatus status)
            throws SQLException {
        String sql = "SELECT COUNT(*) FROM orders WHERE buyer_id = ? AND status = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, buyerId);
            ps.setString(2, Rows.name(status));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public BigDecimal totalSpentByBuyer(Connection connection, int buyerId) throws SQLException {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM orders "
                + "WHERE buyer_id = ? AND status IN ('PAID','ACTIVE','COMPLETED')";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, buyerId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getBigDecimal(1) : BigDecimal.ZERO;
            }
        }
    }

    public List<Order> findBySeller(Connection connection, int sellerId) throws SQLException {
        String sql = SELECT + "WHERE a.seller_id = ? ORDER BY o.created_at DESC LIMIT 20";
        List<Order> result = new ArrayList<Order>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, sellerId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        }
        return result;
    }

    private Order map(ResultSet rs) throws SQLException {
        Order order = new Order();
        order.setId(rs.getInt("id"));
        order.setBuyerId(rs.getInt("buyer_id"));
        order.setBuyerName(rs.getString("buyer_name"));
        order.setAgentId(rs.getInt("agent_id"));
        order.setAgentTitle(rs.getString("agent_title"));
        order.setOrderType(Rows.enumValue(rs, "order_type", Enums.OrderType.class));
        order.setAmount(rs.getBigDecimal("amount"));
        order.setStatus(Rows.enumValue(rs, "status", Enums.OrderStatus.class));
        order.setPaymentId(rs.getString("payment_id"));
        order.setPaidAt(Rows.dateTime(rs, "paid_at"));
        order.setAccessGrantedAt(Rows.dateTime(rs, "access_granted_at"));
        order.setExpiresAt(Rows.dateTime(rs, "expires_at"));
        order.setCreatedAt(Rows.dateTime(rs, "created_at"));
        int reviewId = rs.getInt("review_id");
        order.setReviewed(!rs.wasNull() && reviewId > 0);
        order.setReviewId(order.isReviewed() ? Integer.valueOf(reviewId) : null);
        return order;
    }
}
