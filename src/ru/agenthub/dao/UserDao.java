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
import ru.agenthub.entity.User;

/** Запросы к таблице users. */
public class UserDao {

    private static final String COLUMNS =
            "id, email, password_hash, role, seller_verification_status, full_name, "
            + "phone, company, inn, is_blocked, created_at";

    public User findById(Connection connection, int id) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM users WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public User findByEmail(Connection connection, String email) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM users WHERE email = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public boolean emailExists(Connection connection, String email) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE email = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** Создаёт пользователя и возвращает его id. */
    public int insert(Connection connection, User user) throws SQLException {
        String sql = "INSERT INTO users (email, password_hash, role, seller_verification_status, "
                + "full_name, phone, company, inn) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getEmail());
            ps.setString(2, user.getPasswordHash());
            ps.setString(3, Rows.name(user.getRole()));
            ps.setString(4, Rows.name(user.getSellerVerificationStatus()));
            ps.setString(5, user.getFullName());
            ps.setString(6, user.getPhone());
            ps.setString(7, user.getCompany());
            ps.setString(8, user.getInn());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        }
        throw new SQLException("БД не вернула id нового пользователя");
    }

    /** Меняет статус верификации продавца (БП-2). */
    public void updateVerification(Connection connection, int userId,
                                   Enums.VerificationStatus status,
                                   String company, String inn) throws SQLException {
        String sql = "UPDATE users SET seller_verification_status = ?, company = COALESCE(?, company), "
                + "inn = COALESCE(?, inn), updated_at = NOW() WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, Rows.name(status));
            ps.setString(2, company);
            ps.setString(3, inn);
            ps.setInt(4, userId);
            ps.executeUpdate();
        }
    }

    /** Очередь модерации: продавцы с указанным статусом верификации. */
    public List<User> findByVerificationStatus(Connection connection,
                                               Enums.VerificationStatus status) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM users "
                + "WHERE role = 'SELLER' AND seller_verification_status = ? ORDER BY created_at";
        List<User> result = new ArrayList<User>();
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

    public int countByRole(Connection connection, Enums.Role role) throws SQLException {
        String sql = "SELECT COUNT(*) FROM users WHERE role = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, Rows.name(role));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public int countAll(Connection connection) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT COUNT(*) FROM users");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private User map(ResultSet rs) throws SQLException {
        User user = new User();
        user.setId(rs.getInt("id"));
        user.setEmail(rs.getString("email"));
        user.setPasswordHash(rs.getString("password_hash"));
        user.setRole(Rows.enumValue(rs, "role", Enums.Role.class));
        user.setSellerVerificationStatus(
                Rows.enumValue(rs, "seller_verification_status", Enums.VerificationStatus.class));
        user.setFullName(rs.getString("full_name"));
        user.setPhone(rs.getString("phone"));
        user.setCompany(rs.getString("company"));
        user.setInn(rs.getString("inn"));
        user.setBlocked(rs.getBoolean("is_blocked"));
        user.setCreatedAt(Rows.dateTime(rs, "created_at"));
        return user;
    }
}
