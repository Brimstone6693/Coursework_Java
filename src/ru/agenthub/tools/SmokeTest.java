package ru.agenthub.tools;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;
import ru.agenthub.dao.CatalogQuery;
import ru.agenthub.dao.UserDao;
import ru.agenthub.db.Db;
import ru.agenthub.entity.Agent;
import ru.agenthub.entity.Enums;
import ru.agenthub.entity.Order;
import ru.agenthub.entity.Review;
import ru.agenthub.entity.SandboxSession;
import ru.agenthub.entity.User;
import ru.agenthub.service.AuthService;
import ru.agenthub.service.CatalogService;
import ru.agenthub.service.ModerationService;
import ru.agenthub.service.OrderService;
import ru.agenthub.service.ReviewService;
import ru.agenthub.service.SandboxService;
import ru.agenthub.service.SellerService;
import ru.agenthub.util.AppException;
import ru.agenthub.util.Passwords;

/**
 * Сквозная проверка всех семи бизнес-процессов на реальной базе.
 *
 * Запуск:  java -cp "classes;..\lib\*" ru.agenthub.tools.SmokeTest
 * Данные создаются с уникальным суффиксом, поэтому тест можно повторять.
 */
public final class SmokeTest {

    private static final String SUFFIX = String.valueOf(System.currentTimeMillis() % 1000000);

    private int passed;
    private int failed;

    private final AuthService auth = new AuthService();
    private final SellerService sellers = new SellerService();
    private final ModerationService moderation = new ModerationService();
    private final CatalogService catalog = new CatalogService();
    private final SandboxService sandbox = new SandboxService();
    private final OrderService orders = new OrderService();
    private final ReviewService reviews = new ReviewService();

    public static void main(String[] args) throws Exception {
        String url = System.getProperty("agenthub.db.url", Db.DEFAULT_URL);
        String user = System.getProperty("agenthub.db.user", Db.DEFAULT_USER);
        String password = System.getProperty("agenthub.db.password", Db.DEFAULT_PASSWORD);

        System.out.println("AgentHub · сквозная проверка бизнес-процессов");
        System.out.println("БД: " + url);
        System.out.println("------------------------------------------------------------");

        Db.init(url, user, password);
        SmokeTest test = new SmokeTest();
        try {
            test.run();
        } finally {
            Db.shutdown();
        }

        System.out.println("------------------------------------------------------------");
        System.out.println("Успешно: " + test.passed + ", ошибок: " + test.failed);
        if (test.failed > 0) {
            System.exit(1);
        }
    }

    private void run() throws Exception {
        // ---------------------------------------------------------------- БП-1
        User seller = auth.register("seller" + SUFFIX + "@test.ru", "secret123",
                "Тестовый продавец", "SELLER", "ООО Тест");
        check("БП-1: регистрация продавца", seller.getId() > 0);
        check("БП-1: роль SELLER", seller.getRole() == Enums.Role.SELLER);
        check("БП-1: стартовый статус верификации NOT_SUBMITTED",
                seller.getSellerVerificationStatus() == Enums.VerificationStatus.NOT_SUBMITTED);
        check("БП-1: вход с верным паролем",
                auth.login(seller.getEmail(), "secret123").getId() == seller.getId());
        expectError("БП-1: вход с неверным паролем",
                () -> auth.login(seller.getEmail(), "wrong"));
        expectError("БП-1: повторная регистрация того же e-mail",
                () -> auth.register(seller.getEmail(), "secret123", "Дубль", "BUYER", null));

        User buyer = auth.register("buyer" + SUFFIX + "@test.ru", "secret123",
                "Тестовый покупатель", "BUYER", null);
        User admin = createAdmin("admin" + SUFFIX + "@test.ru");
        check("БП-1: создан администратор", admin.isAdmin());

        // ---------------------------------------------------------------- БП-2
        sellers.submit(seller.getId(), "ООО Тест", "770123456789");
        User afterSubmit = auth.findById(seller.getId());
        check("БП-2: заявка переводит статус в PENDING",
                afterSubmit.getSellerVerificationStatus() == Enums.VerificationStatus.PENDING);
        expectError("БП-2: повторная заявка отклоняется",
                () -> sellers.submit(seller.getId(), "ООО Тест", "770123456789"));

        sellers.approve(seller.getId(), admin);
        check("БП-2: администратор подтверждает продавца",
                auth.findById(seller.getId()).getSellerVerificationStatus()
                        == Enums.VerificationStatus.APPROVED);

        // ---------------------------------------------------------------- БП-3
        String title = "Тестовый агент " + SUFFIX;
        int agentId = moderation.create(seller, title,
                "Агент для проверки бизнес-процессов курсовой работы.",
                "Тестирование", "SUBSCRIPTION", "1990");
        Agent pendingAgent = catalog.find(agentId);
        check("БП-3: карточка создаётся в статусе PENDING",
                pendingAgent.getModerationStatus() == Enums.ModerationStatus.PENDING);
        check("БП-3: до одобрения карточка не опубликована", !pendingAgent.isPublished());

        CatalogQuery beforeApprove = new CatalogQuery().setText(title);
        check("БП-3: неодобренная карточка не видна в каталоге",
                catalog.search(beforeApprove).isEmpty());

        moderation.approve(agentId, admin);
        check("БП-3: после одобрения карточка опубликована",
                catalog.find(agentId).isPublished());

        int rejectedId = moderation.create(seller, "Агент на отклонение " + SUFFIX,
                "Карточка, которую модератор отклонит.", "Тестирование", "ONE_TIME", "500");
        moderation.reject(rejectedId, admin, "Недостаточно информации об агенте");
        check("БП-3: отклонённая карточка не опубликована",
                catalog.find(rejectedId).getModerationStatus() == Enums.ModerationStatus.REJECTED);

        // ---------------------------------------------------------------- БП-4
        List<Agent> found = catalog.search(new CatalogQuery().setText(title));
        check("БП-4: поиск по тексту находит карточку", found.size() == 1);
        List<Agent> byCategory = catalog.search(new CatalogQuery().setCategory("Тестирование"));
        check("БП-4: фильтр по категории работает", !byCategory.isEmpty());
        List<Agent> byPrice = catalog.search(new CatalogQuery()
                .setMinPrice(new BigDecimal("1000")).setMaxPrice(new BigDecimal("3000"))
                .setCategory("Тестирование"));
        check("БП-4: фильтр по диапазону цены работает", !byPrice.isEmpty());
        List<Agent> sorted = catalog.search(new CatalogQuery().setSort("price_asc"));
        boolean ascending = true;
        for (int i = 1; i < sorted.size(); i++) {
            if (sorted.get(i - 1).getPrice().compareTo(sorted.get(i).getPrice()) > 0) {
                ascending = false;
                break;
            }
        }
        check("БП-4: сортировка по цене по возрастанию", ascending);
        check("БП-4: пагинация считает страницы", catalog.pages(new CatalogQuery()) >= 1);

        // ---------------------------------------------------------------- БП-5
        SandboxSession session = sandbox.open(buyer.getId(), agentId);
        check("БП-5: сессия открыта", session.isActive());
        check("БП-5: лимит запросов выставлен", session.getMaxRequests() == SandboxService.MAX_REQUESTS);

        for (int i = 1; i <= SandboxService.MAX_REQUESTS; i++) {
            String reply = sandbox.send(session.getId(), buyer.getId(),
                    "Тестовый вопрос номер " + i);
            if (reply == null || reply.isEmpty()) {
                fail("БП-5: пустой ответ на запрос " + i);
            }
        }
        SandboxSession closed = sandbox.find(session.getId(), buyer.getId());
        check("БП-5: после лимита сессия закрыта автоматически", !closed.isActive());
        check("БП-5: причина закрытия — лимит запросов",
                "request_limit".equals(closed.getClosedReason()));
        expectError("БП-5: запрос в закрытую сессию отклоняется",
                () -> sandbox.send(session.getId(), buyer.getId(), "ещё вопрос"));

        // просроченная сессия закрывается фоновой задачей
        SandboxSession expiring = sandbox.open(buyer.getId(), agentId);
        Db.tx(connection -> {
            // двигаем и начало, и конец: ограничение expires_at > started_at должно соблюдаться
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE sandbox_sessions SET started_at = DATE_SUB(NOW(), INTERVAL 2 HOUR), "
                            + "expires_at = DATE_SUB(NOW(), INTERVAL 1 HOUR) WHERE id = ?")) {
                ps.setInt(1, expiring.getId());
                ps.executeUpdate();
            }
            return null;
        });
        int expired = sandbox.closeExpired();
        check("БП-5: планировщик закрыл просроченную сессию", expired >= 1);
        check("БП-5: статус просроченной сессии EXPIRED",
                sandbox.find(expiring.getId(), buyer.getId()).getStatus()
                        == Enums.SandboxStatus.EXPIRED);

        // ---------------------------------------------------------------- БП-6
        Order order = orders.create(buyer.getId(), agentId);
        check("БП-6: заказ создан в статусе AWAITING_PAYMENT",
                order.getStatus() == Enums.OrderStatus.AWAITING_PAYMENT);
        check("БП-6: сумма скопирована из карточки",
                order.getAmount().compareTo(new BigDecimal("1990.00")) == 0);
        check("БП-6: тип заказа — подписка", order.getOrderType() == Enums.OrderType.SUBSCRIPTION);

        expectError("БП-6: продавец не может купить своего агента",
                () -> orders.create(seller.getId(), agentId));

        Order paid = orders.pay(order.getId(), buyer.getId(), "card");
        check("БП-6: оплата активирует заказ", paid.getStatus() == Enums.OrderStatus.ACTIVE);
        check("БП-6: платёж сохранён", paid.getPaymentId() != null);
        check("БП-6: доступ выдан", paid.getAccessGrantedAt() != null);
        check("БП-6: срок подписки установлен", paid.getExpiresAt() != null);
        expectError("БП-6: повторная оплата отклоняется",
                () -> orders.pay(order.getId(), buyer.getId(), "card"));

        // отказ платёжного шлюза: заказ остаётся неоплаченным
        Order failing = orders.create(buyer.getId(), agentId);
        expectError("БП-6: отказ шлюза возвращает ошибку",
                () -> orders.pay(failing.getId(), buyer.getId(), "fail"));
        check("БП-6: после отказа заказ остаётся неоплаченным",
                orders.find(failing.getId()).getStatus()
                        == Enums.OrderStatus.AWAITING_PAYMENT);

        // ---------------------------------------------------------------- БП-7
        expectError("БП-7: отзыв по активному заказу запрещён",
                () -> reviews.add(buyer.getId(), String.valueOf(order.getId()), "5", "рано"));

        orders.complete(order.getId(), buyer.getId());
        check("БП-7: заказ завершён",
                orders.find(order.getId()).getStatus() == Enums.OrderStatus.COMPLETED);

        Review review = reviews.add(buyer.getId(), String.valueOf(order.getId()), "4",
                "Проверка пересчёта рейтинга");
        check("БП-7: отзыв создан в статусе PENDING",
                review.getStatus() == Enums.ReviewStatus.PENDING);
        expectError("БП-7: второй отзыв по тому же заказу отклоняется",
                () -> reviews.add(buyer.getId(), String.valueOf(order.getId()), "5", "ещё"));

        check("БП-7: до модерации отзыв не влияет на рейтинг",
                catalog.find(agentId).getRatingAvg().compareTo(BigDecimal.ZERO) == 0);

        BigDecimal rating = reviews.moderate(review.getId(), admin, true, null);
        Agent rated = catalog.find(agentId);
        check("БП-7: после публикации рейтинг пересчитан",
                rated.getRatingAvg().compareTo(new BigDecimal("4.00")) == 0);
        check("БП-7: сервис вернул новое значение рейтинга",
                rating.compareTo(new BigDecimal("4.00")) == 0);
        check("БП-7: отзыв опубликован",
                reviews.publishedForAgent(agentId).size() == 1);

        // ------------------------------------------------------ журнал действий
        check("Аудит: действия записаны в журнал", auth.recentActions(100).size() >= 10);
    }

    /* ------------------------------------------------------------------ утилиты */

    private User createAdmin(String email) throws SQLException {
        UserDao users = new UserDao();
        User admin = new User();
        admin.setEmail(email);
        admin.setPasswordHash(Passwords.hash("secret123"));
        admin.setRole(Enums.Role.ADMIN);
        admin.setFullName("Администратор теста");
        return Db.tx(connection -> {
            admin.setId(users.insert(connection, admin));
            return admin;
        });
    }

    private void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("  OK   " + name);
        } else {
            failed++;
            System.out.println("  FAIL " + name);
        }
    }

    private void fail(String name) {
        failed++;
        System.out.println("  FAIL " + name);
    }

    private void expectError(String name, Action action) {
        try {
            action.run();
            failed++;
            System.out.println("  FAIL " + name + " (ошибки не было)");
        } catch (AppException e) {
            passed++;
            System.out.println("  OK   " + name + " -> " + e.getMessage());
        } catch (Exception e) {
            failed++;
            System.out.println("  FAIL " + name + " (неожиданная ошибка: " + e + ")");
        }
    }

    private interface Action {
        void run() throws Exception;
    }
}
