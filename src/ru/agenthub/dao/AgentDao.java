package ru.agenthub.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import ru.agenthub.db.Rows;
import ru.agenthub.entity.Agent;
import ru.agenthub.entity.Enums;

/** Запросы к таблице ai_agents. */
public class AgentDao {

    private static final String SELECT =
            "SELECT a.id, a.seller_id, a.title, a.description, a.category, a.price_model, "
            + "a.price, a.moderation_status, a.rating_avg, a.moderation_comment, "
            + "a.is_published, a.created_at, u.full_name AS seller_name, "
            + "(SELECT COUNT(*) FROM reviews r WHERE r.agent_id = a.id AND r.status = 'PUBLISHED') "
            + "AS reviews_count "
            + "FROM ai_agents a JOIN users u ON u.id = a.seller_id ";

    public Agent findById(Connection connection, int id) throws SQLException {
        String sql = SELECT + "WHERE a.id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /** Карточки продавца для кабинета (БП-3). */
    public List<Agent> findBySeller(Connection connection, int sellerId) throws SQLException {
        String sql = SELECT + "WHERE a.seller_id = ? ORDER BY a.created_at DESC";
        List<Agent> result = new ArrayList<Agent>();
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

    /** Очередь модерации: карточки в статусе PENDING (БП-3). */
    public List<Agent> findByModerationStatus(Connection connection,
                                              Enums.ModerationStatus status) throws SQLException {
        String sql = SELECT + "WHERE a.moderation_status = ? ORDER BY a.updated_at, a.created_at";
        List<Agent> result = new ArrayList<Agent>();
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

    /**
     * Каталог: поиск, фильтры, сортировка, пагинация (БП-4).
     * Собирает WHERE динамически, значения передаются только через параметры.
     */
    public List<Agent> search(Connection connection, CatalogQuery query) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT);
        List<Object> params = new ArrayList<Object>();
        appendFilters(sql, params, query);
        sql.append("ORDER BY ").append(orderBy(query.getSort()));
        sql.append(" LIMIT ? OFFSET ?");
        params.add(query.getPageSize());
        params.add(query.getOffset());

        List<Agent> result = new ArrayList<Agent>();
        try (PreparedStatement ps = connection.prepareStatement(sql.toString())) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        }
        return result;
    }

    /** Сколько всего записей подходит под фильтр — для пагинации. */
    public int count(Connection connection, CatalogQuery query) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT COUNT(*) FROM ai_agents a JOIN users u ON u.id = a.seller_id ");
        List<Object> params = new ArrayList<Object>();
        appendFilters(sql, params, query);
        try (PreparedStatement ps = connection.prepareStatement(sql.toString())) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    /** Условия каталога одинаковы для выборки и для подсчёта. */
    private void appendFilters(StringBuilder sql, List<Object> params, CatalogQuery query) {
        sql.append("WHERE a.moderation_status = 'APPROVED' AND a.is_published = 1 ")
           .append("AND u.is_blocked = 0 ");

        if (query.getText() != null && !query.getText().isEmpty()) {
            sql.append("AND (a.title LIKE ? ESCAPE '\\\\' OR a.description LIKE ? ESCAPE '\\\\') ");
            params.add(Rows.likePattern(query.getText()));
            params.add(Rows.likePattern(query.getText()));
        }
        if (query.getCategory() != null && !query.getCategory().isEmpty()) {
            sql.append("AND a.category = ? ");
            params.add(query.getCategory());
        }
        if (query.getPriceModel() != null) {
            sql.append("AND a.price_model = ? ");
            params.add(query.getPriceModel().name());
        }
        if (query.getMinPrice() != null) {
            sql.append("AND a.price >= ? ");
            params.add(query.getMinPrice());
        }
        if (query.getMaxPrice() != null) {
            sql.append("AND a.price <= ? ");
            params.add(query.getMaxPrice());
        }
    }

    /** Сортировка только по белому списку: значения из запроса в SQL не попадают. */
    private String orderBy(String sort) {
        if ("price_asc".equals(sort)) {
            return "a.price ASC, a.id ASC";
        }
        if ("price_desc".equals(sort)) {
            return "a.price DESC, a.id ASC";
        }
        if ("new".equals(sort)) {
            return "a.created_at DESC, a.id DESC";
        }
        return "a.rating_avg DESC, a.id ASC";
    }

    private void bind(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            ps.setObject(i + 1, params.get(i));
        }
    }

    public int insert(Connection connection, Agent agent) throws SQLException {
        String sql = "INSERT INTO ai_agents (seller_id, title, description, category, price_model, "
                + "price, moderation_status, is_published) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql,
                java.sql.Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, agent.getSellerId());
            ps.setString(2, agent.getTitle());
            ps.setString(3, agent.getDescription());
            ps.setString(4, agent.getCategory());
            ps.setString(5, Rows.name(agent.getPriceModel()));
            ps.setBigDecimal(6, agent.getPrice());
            ps.setString(7, Rows.name(agent.getModerationStatus()));
            ps.setBoolean(8, agent.isPublished());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        }
        throw new SQLException("БД не вернула id новой карточки");
    }

    /** Решение модератора по карточке (БП-3). */
    public void updateModeration(Connection connection, int agentId,
                                 Enums.ModerationStatus status, String comment,
                                 Integer moderatorId, boolean published) throws SQLException {
        String sql = "UPDATE ai_agents SET moderation_status = ?, moderation_comment = ?, "
                + "moderated_by = ?, moderated_at = NOW(), is_published = ?, updated_at = NOW() "
                + "WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, Rows.name(status));
            ps.setString(2, comment);
            if (moderatorId == null) {
                ps.setNull(3, java.sql.Types.INTEGER);
            } else {
                ps.setInt(3, moderatorId);
            }
            ps.setBoolean(4, published);
            ps.setInt(5, agentId);
            ps.executeUpdate();
        }
    }

    /** Правка карточки продавцом (например, после отклонения). */
    public void updateContent(Connection connection, int agentId, String title, String description,
                              String category, Enums.PriceModel priceModel, BigDecimal price)
            throws SQLException {
        String sql = "UPDATE ai_agents SET title = ?, description = ?, category = ?, "
                + "price_model = ?, price = ?, updated_at = NOW() WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, title);
            ps.setString(2, description);
            ps.setString(3, category);
            ps.setString(4, Rows.name(priceModel));
            ps.setBigDecimal(5, price);
            ps.setInt(6, agentId);
            ps.executeUpdate();
        }
    }

    public void updateStatus(Connection connection, int agentId, Enums.ModerationStatus status,
                             String comment, boolean published) throws SQLException {
        String sql = "UPDATE ai_agents SET moderation_status = ?, moderation_comment = ?, "
                + "is_published = ?, updated_at = NOW() WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, Rows.name(status));
            ps.setString(2, comment);
            ps.setBoolean(3, published);
            ps.setInt(4, agentId);
            ps.executeUpdate();
        }
    }

    /**
     * Пересчитывает rating_avg по опубликованным отзывам (БП-7).
     * Возвращает новое значение рейтинга.
     */
    public BigDecimal recalcRating(Connection connection, int agentId) throws SQLException {
        String sql = "UPDATE ai_agents SET rating_avg = COALESCE((SELECT ROUND(AVG(r.rating), 2) "
                + "FROM reviews r WHERE r.agent_id = ? AND r.status = 'PUBLISHED'), 0), "
                + "updated_at = NOW() WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, agentId);
            ps.setInt(2, agentId);
            ps.executeUpdate();
        }
        String select = "SELECT rating_avg FROM ai_agents WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(select)) {
            ps.setInt(1, agentId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getBigDecimal(1) : BigDecimal.ZERO;
            }
        }
    }

    /** Категории, по которым есть опубликованные агенты — для фильтра каталога. */
    public List<String> categories(Connection connection) throws SQLException {
        String sql = "SELECT DISTINCT category FROM ai_agents "
                + "WHERE moderation_status = 'APPROVED' AND is_published = 1 ORDER BY category";
        List<String> result = new ArrayList<String>();
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(rs.getString(1));
            }
        }
        return result;
    }

    public int countBySeller(Connection connection, int sellerId) throws SQLException {        String sql = "SELECT COUNT(*) FROM ai_agents WHERE seller_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, sellerId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public int countPublishedBySeller(Connection connection, int sellerId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM ai_agents WHERE seller_id = ? AND is_published = 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, sellerId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public int countPendingModeration(Connection connection) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT COUNT(*) FROM ai_agents WHERE moderation_status = 'PENDING'");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private Agent map(ResultSet rs) throws SQLException {
        Agent agent = new Agent();
        agent.setId(rs.getInt("id"));
        agent.setSellerId(rs.getInt("seller_id"));
        agent.setSellerName(rs.getString("seller_name"));
        agent.setTitle(rs.getString("title"));
        agent.setDescription(rs.getString("description"));
        agent.setCategory(rs.getString("category"));
        agent.setPriceModel(Rows.enumValue(rs, "price_model", Enums.PriceModel.class));
        agent.setPrice(rs.getBigDecimal("price"));
        agent.setModerationStatus(Rows.enumValue(rs, "moderation_status", Enums.ModerationStatus.class));
        agent.setRatingAvg(rs.getBigDecimal("rating_avg"));
        agent.setModerationComment(rs.getString("moderation_comment"));
        agent.setPublished(rs.getBoolean("is_published"));
        agent.setCreatedAt(Rows.dateTime(rs, "created_at"));
        agent.setReviewsCount(rs.getInt("reviews_count"));
        return agent;
    }
}
