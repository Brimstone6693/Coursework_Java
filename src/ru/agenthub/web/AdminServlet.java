package ru.agenthub.web;

import java.io.IOException;
import java.sql.SQLException;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import ru.agenthub.entity.Agent;
import ru.agenthub.entity.Review;
import ru.agenthub.entity.User;
import ru.agenthub.service.AuthService;
import ru.agenthub.service.ModerationService;
import ru.agenthub.service.ReviewService;
import ru.agenthub.service.SellerService;
import ru.agenthub.util.AppException;

/**
 * Админ-панель: верификация продавцов (БП-2), модерация карточек (БП-3)
 * и модерация отзывов (БП-7) в одном разделе с тремя вкладками.
 */
@WebServlet("/admin")
public class AdminServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final SellerService sellers = new SellerService();
    private final ModerationService moderation = new ModerationService();
    private final ReviewService reviews = new ReviewService();
    private final AuthService auth = new AuthService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User user = Web.currentUser(request);
        if (user == null || !user.isAdmin()) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            request.setAttribute("message",
                    "Раздел доступен только администратору. Войдите под учётной записью admin@agenthub.ru");
            Web.view(request, response, "error.jsp");
            return;
        }

        String tab = Web.param(request, "tab");
        if (tab.isEmpty()) {
            tab = "verify";
        }

        try {
            request.setAttribute("tab", tab);
            request.setAttribute("pendingSellers", sellers.pending());
            request.setAttribute("pendingAgents", moderation.pending());
            request.setAttribute("pendingReviews", reviews.pending());
            request.setAttribute("verifyCount", Integer.valueOf(sellers.pending().size()));
            request.setAttribute("agentsCount", Integer.valueOf(moderation.pending().size()));
            request.setAttribute("reviewsCount", Integer.valueOf(reviews.pending().size()));
            request.setAttribute("audit", auth.recentActions(12));
            Web.view(request, response, "admin.jsp");
        } catch (SQLException e) {
            throw new ServletException("Ошибка загрузки админ-панели", e);
        } catch (AppException e) {
            throw new ServletException("Ошибка данных админ-панели", e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User admin = Web.currentUser(request);
        String action = Web.param(request, "action");
        String tab = "verify";

        try {
            if ("verify-approve".equals(action)) {
                sellers.approve(Web.intParam(request, "sellerId", 0), admin);
                Web.flash(request, "Продавец верифицирован — карточки можно публиковать.");
            } else if ("verify-reject".equals(action)) {
                sellers.reject(Web.intParam(request, "sellerId", 0), admin,
                        Web.param(request, "comment"));
                Web.flash(request, "Заявка продавца отклонена.");
            } else if ("agent-approve".equals(action)) {
                moderation.approve(Web.intParam(request, "agentId", 0), admin);
                Web.flash(request, "Карточка одобрена и опубликована в каталоге.");
                tab = "agents";
            } else if ("agent-reject".equals(action)) {
                moderation.reject(Web.intParam(request, "agentId", 0), admin,
                        Web.param(request, "comment"));
                Web.flash(request, "Карточка отклонена, продавец увидит комментарий.");
                tab = "agents";
            } else if ("review-approve".equals(action)) {
                reviews.moderate(Web.intParam(request, "reviewId", 0), admin, true, null);
                Web.flash(request, "Отзыв опубликован, рейтинг агента пересчитан.");
                tab = "reviews";
            } else if ("review-reject".equals(action)) {
                reviews.moderate(Web.intParam(request, "reviewId", 0), admin, false,
                        Web.param(request, "comment"));
                Web.flash(request, "Отзыв отклонён.");
                tab = "reviews";
            }
            Web.redirect(response, request.getContextPath() + "/admin?tab=" + tab);
        } catch (AppException e) {
            Web.flashError(request, e.getMessage());
            Web.redirect(response, request.getContextPath() + "/admin?tab=" + tab);
        } catch (SQLException e) {
            throw new ServletException("Ошибка обработки действия администратора", e);
        }
    }
}
