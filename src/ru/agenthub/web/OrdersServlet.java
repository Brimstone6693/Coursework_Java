package ru.agenthub.web;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import ru.agenthub.entity.Enums;
import ru.agenthub.entity.Order;
import ru.agenthub.entity.User;
import ru.agenthub.service.OrderService;
import ru.agenthub.service.ReviewService;
import ru.agenthub.util.AppException;

/**
 * Заказы покупателя и работа с отзывами (БП-6, БП-7).
 * Отзыв можно оставить только по завершённому заказу.
 */
@WebServlet("/orders")
public class OrdersServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final OrderService orders = new OrderService();
    private final ReviewService reviews = new ReviewService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User user = Web.currentUser(request);
        try {
            List<Order> list = orders.byBuyer(user.getId());
            request.setAttribute("orders", list);
            request.setAttribute("total", Integer.valueOf(list.size()));
            request.setAttribute("activeCount", Integer.valueOf(
                    orders.countByBuyerAndStatus(user.getId(), Enums.OrderStatus.ACTIVE)));
            request.setAttribute("awaitingCount", Integer.valueOf(
                    orders.countByBuyerAndStatus(user.getId(), Enums.OrderStatus.AWAITING_PAYMENT)));
            java.math.BigDecimal spent = orders.totalSpentByBuyer(user.getId());
            request.setAttribute("spent", spent);
            request.setAttribute("spentLabel", ru.agenthub.util.Format.money(spent));
            Web.view(request, response, "orders.jsp");
        } catch (SQLException e) {
            throw new ServletException("Ошибка загрузки заказов", e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User user = Web.currentUser(request);
        String action = Web.param(request, "action");
        int orderId = Web.intParam(request, "orderId", 0);

        try {
            if ("complete".equals(action)) {
                orders.complete(orderId, user.getId());
                Web.flash(request, "Заказ завершён. Теперь можно оставить отзыв.");
            } else if ("cancel".equals(action)) {
                orders.cancel(orderId, user.getId());
                Web.flash(request, "Заказ отменён");
            } else if ("review".equals(action)) {
                reviews.add(user.getId(), String.valueOf(orderId),
                        Web.param(request, "rating"), Web.param(request, "comment"));
                Web.flash(request, "Спасибо! Отзыв отправлен на модерацию.");
            }
            Web.redirect(response, request.getContextPath() + "/orders");
        } catch (AppException e) {
            Web.flashError(request, e.getMessage());
            Web.redirect(response, request.getContextPath() + "/orders");
        } catch (SQLException e) {
            throw new ServletException("Ошибка обработки заказа", e);
        }
    }
}
