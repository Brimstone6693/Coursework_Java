package ru.agenthub.service;

import java.sql.SQLException;
import java.util.List;
import ru.agenthub.dao.AuditDao;
import ru.agenthub.dao.UserDao;
import ru.agenthub.db.Db;
import ru.agenthub.entity.Enums;
import ru.agenthub.entity.User;
import ru.agenthub.util.AppException;
import ru.agenthub.util.Passwords;
import ru.agenthub.util.Validators;

/**
 * БП-1. Регистрация и аутентификация.
 *
 * Регистрация создаёт пользователя с ролью покупателя или продавца,
 * вход проверяет пароль по хешу и блокировку аккаунта.
 */
public class AuthService {

    private final UserDao users = new UserDao();
    private final AuditDao auditDao = new AuditDao();

    public User register(String email, String password, String fullName, String roleParam,
                         String company) throws AppException, SQLException {
        String normalizedEmail = Validators.email(email);
        Validators.password(password);
        String name = Validators.text(fullName, "Имя", 150);

        Enums.Role role = Enums.parse(Enums.Role.class, roleParam, Enums.Role.BUYER);
        if (role == Enums.Role.ADMIN) {
            throw new AppException("Роль администратора назначается только внутри системы");
        }

        return Db.tx(connection -> {
            if (users.emailExists(connection, normalizedEmail)) {
                throw new AppException("Пользователь с таким e-mail уже зарегистрирован");
            }

            User user = new User();
            user.setEmail(normalizedEmail);
            user.setPasswordHash(Passwords.hash(password));
            user.setRole(role);
            user.setFullName(name);
            user.setCompany(Validators.trim(company));
            // продавец начинает с неподанной заявки на верификацию
            user.setSellerVerificationStatus(
                    role == Enums.Role.SELLER ? Enums.VerificationStatus.NOT_SUBMITTED : null);

            int id = users.insert(connection, user);
            user.setId(id);
            Audit.write(connection, id, "USER_REGISTERED", "users", id,
                    "Регистрация: " + normalizedEmail + ", роль " + role.name());
            return user;
        });
    }

    public User login(String email, String password) throws AppException, SQLException {
        String normalizedEmail = Validators.email(email);
        if (password == null || password.isEmpty()) {
            throw new AppException("Введите пароль");
        }

        User user = Db.read(connection -> users.findByEmail(connection, normalizedEmail));
        if (user == null || !Passwords.matches(password, user.getPasswordHash())) {
            // одна и та же формулировка: не подсказываем, существует ли аккаунт
            throw new AppException("Неверный e-mail или пароль");
        }
        if (user.isBlocked()) {
            throw new AppException("Аккаунт заблокирован администратором");
        }

        Db.tx(connection -> {
            Audit.write(connection, user.getId(), "USER_LOGIN", "users", user.getId(),
                    "Вход в систему");
            return null;
        });
        return user;
    }

    public User findById(int id) throws SQLException, AppException {
        return Db.read(connection -> users.findById(connection, id));
    }

    /** Число записей в журнале по действию — используется на странице администратора. */
    public int countAudit(String action) throws SQLException, AppException {
        return Db.read(connection -> auditDao.countByAction(connection, action));
    }

    public List<ru.agenthub.entity.AuditRecord> recentActions(int limit)
            throws SQLException, AppException {
        return Db.read(connection -> auditDao.recent(connection, limit));
    }
}
