package ru.agenthub.service;

import java.sql.SQLException;
import java.util.List;
import ru.agenthub.dao.UserDao;
import ru.agenthub.db.Db;
import ru.agenthub.entity.Enums;
import ru.agenthub.entity.User;
import ru.agenthub.util.AppException;
import ru.agenthub.util.Validators;

/**
 * БП-2. Верификация продавца.
 *
 * Продавец подаёт заявку с реквизитами, администратор проверяет данные
 * и меняет статус seller_verification_status. Без статуса APPROVED
 * продавец не может публиковать карточки агентов.
 */
public class SellerService {

    private final UserDao users = new UserDao();

    /** Заявка продавца: NOT_SUBMITTED / REJECTED -> PENDING. */
    public void submit(int sellerId, String company, String inn) throws AppException, SQLException {
        Db.tx(connection -> {
            User seller = users.findById(connection, sellerId);
            if (seller == null || !seller.isSeller()) {
                throw new AppException("Заявка на верификацию доступна только продавцу");
            }
            if (seller.getSellerVerificationStatus() == Enums.VerificationStatus.APPROVED) {
                throw new AppException("Верификация уже пройдена");
            }
            if (seller.getSellerVerificationStatus() == Enums.VerificationStatus.PENDING) {
                throw new AppException("Заявка уже находится на проверке");
            }

            String companyValue = Validators.text(company, "Компания", 150);
            String innValue = Validators.text(inn, "ИНН", 12);
            if (!innValue.matches("\\d{10}|\\d{12}")) {
                throw new AppException("ИНН должен содержать 10 или 12 цифр");
            }

            users.updateVerification(connection, sellerId, Enums.VerificationStatus.PENDING,
                    companyValue, innValue);
            Audit.write(connection, sellerId, "SELLER_VERIFICATION_SUBMITTED", "users", sellerId,
                    "Заявка на верификацию: " + companyValue + ", ИНН " + innValue);
            return null;
        });
    }

    /** Решение администратора: подтвердить продавца. */
    public void approve(int sellerId, User admin) throws AppException, SQLException {
        decision(sellerId, admin, Enums.VerificationStatus.APPROVED, null);
    }

    /** Решение администратора: отклонить заявку с причиной. */
    public void reject(int sellerId, User admin, String comment) throws AppException, SQLException {
        String reason = Validators.text(comment, "Причина отказа", 500);
        decision(sellerId, admin, Enums.VerificationStatus.REJECTED, reason);
    }

    private void decision(int sellerId, User admin, Enums.VerificationStatus target,
                          String reason) throws AppException, SQLException {
        requireAdmin(admin);
        Db.tx(connection -> {
            User seller = users.findById(connection, sellerId);
            if (seller == null || !seller.isSeller()) {
                throw new AppException("Продавец не найден");
            }
            if (seller.getSellerVerificationStatus() != Enums.VerificationStatus.PENDING) {
                throw new AppException("Заявка не находится на проверке");
            }

            users.updateVerification(connection, sellerId, target, null, null);
            Audit.write(connection, admin.getId(),
                    target == Enums.VerificationStatus.APPROVED
                            ? "SELLER_VERIFICATION_APPROVED"
                            : "SELLER_VERIFICATION_REJECTED",
                    "users", sellerId,
                    target == Enums.VerificationStatus.APPROVED
                            ? "Продавец верифицирован администратором " + admin.getEmail()
                            : "Заявка отклонена: " + reason);
            return null;
        });
    }

    /** Очередь заявок для администратора. */
    public List<User> pending() throws SQLException {
        return Db.read(connection -> users.findByVerificationStatus(
                connection, Enums.VerificationStatus.PENDING));
    }

    private void requireAdmin(User admin) throws AppException {
        if (admin == null || !admin.isAdmin()) {
            throw new AppException("Действие доступно только администратору");
        }
    }
}
