package ru.agenthub.service;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import ru.agenthub.dao.AgentDao;
import ru.agenthub.dao.OrderDao;
import ru.agenthub.db.Db;
import ru.agenthub.entity.Agent;
import ru.agenthub.entity.Enums;
import ru.agenthub.entity.Order;
import ru.agenthub.util.AppException;

/**
 * БП-6. Оформление, оплата и активация заказа.
 *
 * Заказ создаётся со статусом AWAITING_PAYMENT, сумма фиксируется на момент
 * покупки. После успешного списания заказ становится ACTIVE, а покупатель
 * получает доступ к агенту; продавец видит продажу в кабинете.
 */
public class OrderService {

    /** Срок подписки в днях. */
    private static final int SUBSCRIPTION_DAYS = 30;

    private final OrderDao orders = new OrderDao();
    private final AgentDao agents = new AgentDao();
    private final BillingGateway billing = new BillingGateway.Simulated();

    /**
     * Создаёт заказ (или возвращает уже созданный неоплаченный).
     * Цена копируется в заказ, чтобы изменение прайса не влияло на историю.
     */
    public Order create(int buyerId, int agentId) throws AppException, SQLException {
        return Db.tx(connection -> {
            Agent agent = agents.findById(connection, agentId);
            if (agent == null) {
                throw new AppException("Агент не найден");
            }
            if (agent.getModerationStatus() != Enums.ModerationStatus.APPROVED
                    || !agent.isPublished()) {
                throw new AppException("Агент недоступен для покупки: карточка не опубликована");
            }
            if (agent.getSellerId() == buyerId) {
                throw new AppException("Нельзя купить собственного агента");
            }

            Order existing = orders.findAwaiting(connection, buyerId, agentId);
            if (existing != null) {
                return existing;
            }

            Order order = new Order();
            order.setBuyerId(buyerId);
            order.setAgentId(agentId);
            order.setAmount(agent.getPrice());
            order.setOrderType(agent.getPriceModel() == Enums.PriceModel.SUBSCRIPTION
                    ? Enums.OrderType.SUBSCRIPTION
                    : Enums.OrderType.ONE_TIME);
            order.setStatus(Enums.OrderStatus.AWAITING_PAYMENT);

            int id = orders.insert(connection, order);
            order.setId(id);
            Audit.write(connection, buyerId, "ORDER_CREATED", "orders", id,
                    "Заказ на «" + agent.getTitle() + "» на сумму " + order.getAmountLabel());
            return order;
        });
    }

    public Order find(int orderId) throws SQLException {
        return Db.read(connection -> orders.findById(connection, orderId));
    }

    public List<Order> byBuyer(int buyerId) throws SQLException {
        return Db.read(connection -> orders.findByBuyer(connection, buyerId));
    }

    public List<Order> bySeller(int sellerId) throws SQLException {
        return Db.read(connection -> orders.findBySeller(connection, sellerId));
    }

    /** Выручка продавца по оплаченным заказам — для кабинета. */
    public java.math.BigDecimal revenueBySeller(int sellerId) throws SQLException {
        return Db.read(connection -> orders.revenueBySeller(connection, sellerId));
    }

    public java.math.BigDecimal totalSpentByBuyer(int buyerId) throws SQLException {
        return Db.read(connection -> orders.totalSpentByBuyer(connection, buyerId));
    }

    /** Сколько заказов покупателя находятся в заданном статусе — для KPI. */
    public int countByBuyerAndStatus(int buyerId, Enums.OrderStatus status) throws SQLException {
        return Db.read(connection -> orders.countByBuyerAndStatus(connection, buyerId, status));
    }

    /**
     * Проводит оплату. При отказе шлюза заказ остаётся неоплаченным,
     * чтобы покупатель мог повторить попытку.
     */
    public Order pay(int orderId, int buyerId, String paymentMethod)
            throws AppException, SQLException {
        Order order = find(orderId);
        if (order == null) {
            throw new AppException("Заказ не найден");
        }
        if (order.getBuyerId() != buyerId) {
            throw new AppException("Это заказ другого покупателя");
        }
        if (order.getStatus() == Enums.OrderStatus.ACTIVE
                || order.getStatus() == Enums.OrderStatus.COMPLETED) {
            throw new AppException("Заказ уже оплачен");
        }
        if (!order.isAwaitingPayment()) {
            throw new AppException("Заказ нельзя оплатить в статусе «" + order.getStatusLabel() + "»");
        }

        String description = "Order #" + orderId
                + (paymentMethod == null ? "" : " " + paymentMethod);
        BillingGateway.PaymentResult result = billing.charge(order.getAmount(), description);

        if (!result.isSuccess()) {
            Db.tx(connection -> {
                Audit.write(connection, buyerId, "PAYMENT_FAILED", "orders", orderId,
                        "Отказ биллинга: " + result.getError());
                return null;
            });
            throw new AppException("Платёж отклонён: " + result.getError());
        }

        LocalDateTime expiresAt = order.getOrderType() == Enums.OrderType.SUBSCRIPTION
                ? LocalDateTime.now().plusDays(SUBSCRIPTION_DAYS)
                : null;

        Db.tx(connection -> {
            orders.markActive(connection, orderId, result.getPaymentId(), expiresAt);
            Audit.write(connection, buyerId, "ORDER_PAID", "orders", orderId,
                    "Платёж " + result.getPaymentId() + ", сумма " + order.getAmountLabel());
            Audit.write(connection, buyerId, "ACCESS_GRANTED", "orders", orderId,
                    "Доступ к агенту выдан сразу после оплаты");
            return null;
        });
        return find(orderId);
    }

    /** Завершение заказа: после него покупатель может оставить отзыв (БП-7). */
    public void complete(int orderId, int buyerId) throws AppException, SQLException {
        Order order = find(orderId);
        if (order == null) {
            throw new AppException("Заказ не найден");
        }
        if (order.getBuyerId() != buyerId) {
            throw new AppException("Это заказ другого покупателя");
        }
        if (order.getStatus() != Enums.OrderStatus.ACTIVE) {
            throw new AppException("Завершить можно только активный заказ");
        }
        Db.tx(connection -> {
            orders.updateStatus(connection, orderId, Enums.OrderStatus.COMPLETED);
            Audit.write(connection, buyerId, "ORDER_COMPLETED", "orders", orderId,
                    "Заказ завершён, доступен отзыв");
            return null;
        });
    }

    /**
     * Отмена неоплаченного заказа. Нужна, чтобы «брошенные» заказы
     * не висели в статусе AWAITING_PAYMENT.
     */
    public void cancel(int orderId, int buyerId) throws AppException, SQLException {
        Order order = find(orderId);
        if (order == null || order.getBuyerId() != buyerId) {
            throw new AppException("Заказ не найден");
        }
        if (!order.isAwaitingPayment()) {
            throw new AppException("Отменить можно только неоплаченный заказ");
        }
        Db.tx(connection -> {
            orders.updateStatus(connection, orderId, Enums.OrderStatus.CANCELLED);
            Audit.write(connection, buyerId, "ORDER_CANCELLED", "orders", orderId,
                    "Заказ отменён покупателем");
            return null;
        });
    }
}
