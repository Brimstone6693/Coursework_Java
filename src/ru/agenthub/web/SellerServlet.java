package ru.agenthub.web;

import java.io.IOException;
import java.sql.SQLException;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import ru.agenthub.entity.Enums;
import ru.agenthub.entity.User;
import ru.agenthub.service.AuthService;
import ru.agenthub.service.ModerationService;
import ru.agenthub.service.OrderService;
import ru.agenthub.service.SellerService;
import ru.agenthub.util.AppException;

/**
 * Кабинет продавца: верификация (БП-2) и карточки агентов (БП-3).
 */
@WebServlet("/seller")
public class SellerServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final SellerService sellers = new SellerService();
    private final ModerationService moderation = new ModerationService();
    private final OrderService orders = new OrderService();
    private final AuthService auth = new AuthService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User sessionUser = Web.currentUser(request);
        if (!sessionUser.isSeller()) {
            Web.flashError(request, "Кабинет продавца доступен только продавцу");
            Web.redirect(response, request.getContextPath() + "/catalog");
            return;
        }

        try {
            // статус верификации мог измениться администратором — читаем свежие данные
            User seller = auth.findById(sessionUser.getId());
            request.getSession().setAttribute(Web.SESSION_USER, seller);

            request.setAttribute("seller", seller);
            request.setAttribute("agents", moderation.bySeller(seller.getId()));
            request.setAttribute("sales", orders.bySeller(seller.getId()));
            java.math.BigDecimal revenue = orders.revenueBySeller(seller.getId());
            request.setAttribute("revenue", revenue);
            request.setAttribute("revenueLabel", ru.agenthub.util.Format.money(revenue));
            request.setAttribute("publishedCount", Integer.valueOf(
                    countPublished(seller.getId())));
            request.setAttribute("pendingCount", Integer.valueOf(
                    countPending(seller.getId())));
            Web.view(request, response, "seller.jsp");
        } catch (SQLException e) {
            throw new ServletException("Ошибка загрузки кабинета продавца", e);
        } catch (AppException e) {
            throw new ServletException("Ошибка данных продавца", e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User user = Web.currentUser(request);
        String action = Web.param(request, "action");

        try {
            if ("verify".equals(action)) {
                sellers.submit(user.getId(), Web.param(request, "company"),
                        Web.param(request, "inn"));
                refreshSession(request, user);
                Web.flash(request, "Заявка на верификацию отправлена администратору.");
            } else if ("create-agent".equals(action)) {
                moderation.create(user, Web.param(request, "title"),
                        Web.param(request, "description"), Web.param(request, "category"),
                        Web.param(request, "priceModel"), Web.param(request, "price"));
                Web.flash(request, "Карточка создана и отправлена на модерацию.");
            } else if ("submit-agent".equals(action)) {
                moderation.submit(Web.intParam(request, "agentId", 0), user);
                Web.flash(request, "Карточка отправлена на модерацию повторно.");
            }
            Web.redirect(response, request.getContextPath() + "/seller");
        } catch (AppException e) {
            Web.flashError(request, e.getMessage());
            Web.redirect(response, request.getContextPath() + "/seller");
        } catch (SQLException e) {
            throw new ServletException("Ошибка в кабинете продавца", e);
        }
    }

    private void refreshSession(HttpServletRequest request, User user)
            throws SQLException, AppException {
        User fresh = auth.findById(user.getId());
        request.getSession().setAttribute(Web.SESSION_USER, fresh);
    }

    private int countPublished(int sellerId) throws SQLException {
        return ru.agenthub.db.Db.read(connection ->
                new ru.agenthub.dao.AgentDao().countPublishedBySeller(connection, sellerId));
    }

    private int countPending(int sellerId) throws SQLException, AppException {
        int pending = 0;
        for (ru.agenthub.entity.Agent agent : moderation.bySeller(sellerId)) {
            if (agent.getModerationStatus() == Enums.ModerationStatus.PENDING) {
                pending++;
            }
        }
        return pending;
    }
}
