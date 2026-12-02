package ru.agenthub.service;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import ru.agenthub.dao.AgentDao;
import ru.agenthub.dao.OrderDao;
import ru.agenthub.dao.ReviewDao;
import ru.agenthub.db.Db;
import ru.agenthub.entity.Enums;
import ru.agenthub.entity.Order;
import ru.agenthub.entity.Review;
import ru.agenthub.entity.User;
import ru.agenthub.util.AppException;
import ru.agenthub.util.Format;
import ru.agenthub.util.Validators;

/**
 * БП-7. Сбор отзывов и пересчёт рейтинга агента.
 *
 * Отзыв пишется только по завершённому заказу и только один раз.
 * После модерации публикуется, и средний рейтинг агента пересчитывается
 * в той же транзакции.
 */
public class ReviewService {

    private final ReviewDao reviews = new ReviewDao();
    private final OrderDao orders = new OrderDao();
    private final AgentDao agents = new AgentDao();

    public Review add(int buyerId, String orderId, String rating, String comment)
            throws AppException, SQLException {
        int parsedOrderId = Validators.id(orderId, "Заказ");
        int parsedRating = Validators.integer(rating, "Оценка", 1, 5);
        String text = Validators.trim(comment);
        if (text.length() > 2000) {
            throw new AppException("Комментарий длиннее 2000 символов");
        }

        return Db.tx(connection -> {
            Order order = orders.findById(connection, parsedOrderId);
            if (order == null) {
                throw new AppException("Заказ не найден");
            }
            if (order.getBuyerId() != buyerId) {
                throw new AppException("Отзыв можно оставить только по своему заказу");
            }
            if (order.getStatus() != Enums.OrderStatus.COMPLETED) {
                throw new AppException("Отзыв доступен после завершения заказа");
            }
            if (reviews.existsByOrder(connection, parsedOrderId)) {
                throw new AppException("По этому заказу отзыв уже оставлен");
            }

            Review review = new Review();
            review.setOrderId(parsedOrderId);
            review.setBuyerId(buyerId);
            review.setAgentId(order.getAgentId());
            review.setRating(parsedRating);
            review.setComment(text.isEmpty() ? null : text);
            review.setStatus(Enums.ReviewStatus.PENDING);

            int id = reviews.insert(connection, review);
            review.setId(id);
            Audit.write(connection, buyerId, "REVIEW_CREATED", "reviews", id,
                    "Отзыв по заказу #" + parsedOrderId + ", оценка " + parsedRating);
            return review;
        });
    }

    /**
     * Модерация отзыва. Публикация сразу пересчитывает рейтинг агента,
     * поэтому каталог и карточка показывают согласованное значение.
     */
    public BigDecimal moderate(int reviewId, User admin, boolean approve, String comment)
            throws AppException, SQLException {
        if (admin == null || !admin.isAdmin()) {
            throw new AppException("Действие доступно только администратору");
        }
        return Db.tx(connection -> {
            Review review = reviews.findById(connection, reviewId);
            if (review == null) {
                throw new AppException("Отзыв не найден");
            }
            if (review.getStatus() != Enums.ReviewStatus.PENDING) {
                throw new AppException("Отзыв уже проверен");
            }

            Enums.ReviewStatus target = approve
                    ? Enums.ReviewStatus.PUBLISHED
                    : Enums.ReviewStatus.REJECTED;
            reviews.updateStatus(connection, reviewId, target, admin.getId());

            BigDecimal avg = null;
            if (approve) {
                avg = agents.recalcRating(connection, review.getAgentId());
                Audit.write(connection, admin.getId(), "REVIEW_PUBLISHED", "reviews", reviewId,
                        "Опубликован, рейтинг агента #" + review.getAgentId()
                                + " пересчитан: " + Format.rating(avg));
            } else {
                Audit.write(connection, admin.getId(), "REVIEW_REJECTED", "reviews", reviewId,
                        "Отклонён: " + Validators.trim(comment));
            }
            return avg == null ? BigDecimal.ZERO : avg;
        });
    }

    public List<Review> publishedForAgent(int agentId) throws SQLException {
        return Db.read(connection -> reviews.findPublishedByAgent(connection, agentId));
    }

    public List<Review> pending() throws SQLException {
        return Db.read(connection -> reviews.findByStatus(
                connection, Enums.ReviewStatus.PENDING));
    }

    public int countPending() throws SQLException {
        return Db.read(connection -> reviews.countByStatus(
                connection, Enums.ReviewStatus.PENDING));
    }
}
