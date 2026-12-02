package ru.agenthub.web;

import java.io.IOException;
import java.sql.SQLException;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import ru.agenthub.entity.Agent;
import ru.agenthub.entity.Enums;
import ru.agenthub.entity.Order;
import ru.agenthub.entity.User;
import ru.agenthub.service.CatalogService;
import ru.agenthub.service.OrderService;
import ru.agenthub.util.AppException;

/**
 * БП-6. Оформление заказа и оплата.
 *
 * GET создаёт (или находит) заказ со статусом AWAITING_PAYMENT,
 * POST проводит оплату и выдаёт доступ.
 */
@WebServlet("/checkout")
public class CheckoutServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final OrderService orders = new OrderService();
    private final CatalogService catalog = new CatalogService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User user = Web.currentUser(request);
        int agentId = Web.intParam(request, "agentId", 0);
        try {
            Agent agent = catalog.find(agentId);
            if (agent == null || agent.getModerationStatus() != Enums.ModerationStatus.APPROVED
                    || !agent.isPublished()) {
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                request.setAttribute("message", "Агент недоступен для покупки");
                Web.view(request, response, "error.jsp");
                return;
            }
            Order order = orders.create(user.getId(), agentId);
            request.setAttribute("agent", agent);
            request.setAttribute("order", order);
            Web.view(request, response, "checkout.jsp");
        } catch (AppException e) {
            Web.flashError(request, e.getMessage());
            Web.redirect(response, request.getContextPath() + "/catalog");
        } catch (SQLException e) {
            throw new ServletException("Ошибка оформления заказа", e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User user = Web.currentUser(request);
        int orderId = Web.intParam(request, "orderId", 0);
        String method = Web.param(request, "method");
        try {
            Order order = orders.pay(orderId, user.getId(), method);
            Web.flash(request, "Оплата прошла. Доступ к агенту «" + order.getAgentTitle()
                    + "» выдан, заказ №" + order.getId() + " активен.");
            Web.redirect(response, request.getContextPath() + "/orders");
        } catch (AppException e) {
            Web.flashError(request, e.getMessage());
            Web.redirect(response, request.getContextPath() + "/orders");
        } catch (SQLException e) {
            throw new ServletException("Ошибка оплаты", e);
        }
    }
}
