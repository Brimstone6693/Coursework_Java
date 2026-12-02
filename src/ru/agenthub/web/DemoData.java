package ru.agenthub.web;

import java.sql.SQLException;
import ru.agenthub.dao.UserDao;
import ru.agenthub.db.Db;
import ru.agenthub.entity.Enums;
import ru.agenthub.entity.Order;
import ru.agenthub.entity.Review;
import ru.agenthub.entity.User;
import ru.agenthub.service.AuthService;
import ru.agenthub.service.ModerationService;
import ru.agenthub.service.OrderService;
import ru.agenthub.service.ReviewService;
import ru.agenthub.service.SellerService;
import ru.agenthub.util.AppException;
import ru.agenthub.util.Passwords;

/**
 * Демонстрационные данные для первого запуска.
 *
 * Создаются не прямыми INSERT, а через бизнес-сервисы: так демо-база сразу
 * проходит те же проверки, что и работа пользователя (верификация, модерация,
 * оплата, публикация отзыва).
 */
public class DemoData {

    private final AuthService auth = new AuthService();
    private final SellerService sellers = new SellerService();
    private final ModerationService moderation = new ModerationService();
    private final OrderService orders = new OrderService();
    private final ReviewService reviews = new ReviewService();
    private final UserDao users = new UserDao();

    /** @return true, если данные были созданы. */
    public boolean seedIfEmpty() throws SQLException, AppException {
        int existing = Db.read(users::countAll);
        if (existing > 0) {
            return false;
        }

        User admin = createAdmin("admin@agenthub.ru", "admin123", "Администратор");
        User seller = auth.register("seller@agenthub.ru", "seller123", "Анна Смирнова",
                "SELLER", "ИП Смирнова А. В.");
        User lab = auth.register("lab@agenthub.ru", "seller123", "ООО «НейроЛаб»",
                "SELLER", "ООО «НейроЛаб»");
        User buyer = auth.register("buyer@agenthub.ru", "buyer123", "Иван Петров",
                "BUYER", null);

        // БП-2: первый продавец верифицирован, второй остаётся в очереди
        sellers.submit(seller.getId(), "ИП Смирнова А. В.", "770123456789");
        sellers.approve(seller.getId(), admin);
        sellers.submit(lab.getId(), "ООО «НейроЛаб»", "7709876543");

        // БП-3: четыре карточки одобрены, одна отклонена, одна ждёт проверки
        int lawyer = moderation.create(seller, "Юрист-консультант",
                "Отвечает на вопросы по договорам, проверяет риски и готовит проекты "
                        + "правовых документов со ссылками на нормы.",
                "Юристы", "SUBSCRIPTION", "4900");
        int analyst = moderation.create(seller, "Аналитик маркетплейсов",
                "Собирает данные по нишам, считает юнит-экономику и формирует отчёт "
                        + "с рекомендациями по ассортименту.",
                "Аналитика", "ONE_TIME", "12900");
        int copywriter = moderation.create(seller, "Копирайтер для лендингов",
                "Генерирует тексты для посадочных страниц по брифу, учитывает tone of voice "
                        + "и структуру AIDA.",
                "Маркетинг", "PER_REQUEST", "290");
        int hr = moderation.create(seller, "HR-ассистент по подбору",
                "Разбирает резюме, сопоставляет с вакансией, готовит вопросы для интервью "
                        + "и краткое саммари по кандидату.",
                "HR", "SUBSCRIPTION", "3900");
        int translator = moderation.create(seller, "Переводчик документов",
                "Переводит юридические и технические тексты, сохраняя терминологию.",
                "Переводы", "PER_REQUEST", "120");

        moderation.approve(lawyer, admin);
        moderation.approve(analyst, admin);
        moderation.approve(copywriter, admin);
        moderation.approve(hr, admin);
        moderation.reject(translator, admin,
                "В описании нет сведений о поддерживаемых языках и ограничениях по объёму.");

        // карточка, которая останется в очереди модерации
        moderation.create(seller, "Бухгалтер-помощник",
                "Помогает с проводками, готовит справки и напоминает о сроках отчётности. "
                        + "Работает по РСБУ.",
                "Финансы", "SUBSCRIPTION", "5500");

        // БП-6 и БП-7: завершённый заказ с опубликованным отзывом
        Order completed = orders.create(buyer.getId(), hr);
        completed = orders.pay(completed.getId(), buyer.getId(), "card");
        orders.complete(completed.getId(), buyer.getId());
        Review review = reviews.add(buyer.getId(), String.valueOf(completed.getId()), "5",
                "Отлично отсеивает нерелевантные резюме, экономит около двух часов в день.");
        reviews.moderate(review.getId(), admin, true, null);

        // активная подписка
        Order active = orders.create(buyer.getId(), lawyer);
        orders.pay(active.getId(), buyer.getId(), "card");

        // завершённый заказ без отзыва — на нём можно проверить кнопку «Оставить отзыв»
        Order toReview = orders.create(buyer.getId(), copywriter);
        toReview = orders.pay(toReview.getId(), buyer.getId(), "card");
        orders.complete(toReview.getId(), buyer.getId());

        // неоплаченный заказ: виден в разделе «Мои заказы»
        orders.create(buyer.getId(), analyst);

        // отзыв, ожидающий модерации
        Order pendingReviewOrder = orders.create(buyer.getId(), analyst);
        pendingReviewOrder = orders.pay(pendingReviewOrder.getId(), buyer.getId(), "card");
        orders.complete(pendingReviewOrder.getId(), buyer.getId());
        reviews.add(buyer.getId(), String.valueOf(pendingReviewOrder.getId()), "4",
                "Отчёт полезный, но хотелось бы больше данных по конкурентам.");

        return true;
    }

    /** Администратора нельзя создать через регистрацию — только напрямую. */
    private User createAdmin(String email, String password, String name)
            throws SQLException, AppException {
        User admin = new User();
        admin.setEmail(email);
        admin.setPasswordHash(Passwords.hash(password));
        admin.setRole(Enums.Role.ADMIN);
        admin.setFullName(name);
        admin.setSellerVerificationStatus(null);

        return Db.tx(connection -> {
            int id = users.insert(connection, admin);
            admin.setId(id);
            return admin;
        });
    }
}
