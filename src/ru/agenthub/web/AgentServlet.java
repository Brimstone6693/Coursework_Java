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
import ru.agenthub.entity.User;
import ru.agenthub.service.CatalogService;
import ru.agenthub.service.ReviewService;
import ru.agenthub.util.AppException;

/** Карточка агента с опубликованными отзывами. */
@WebServlet("/agent")
public class AgentServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final CatalogService catalog = new CatalogService();
    private final ReviewService reviews = new ReviewService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        int id = Web.intParam(request, "id", 0);
        try {
            Agent agent = id == 0 ? null : catalog.find(id);
            if (agent == null) {
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                request.setAttribute("message", "Агент не найден");
                Web.view(request, response, "error.jsp");
                return;
            }

            User user = Web.currentUser(request);
            boolean visible = agent.getModerationStatus() == Enums.ModerationStatus.APPROVED
                    && agent.isPublished();
            boolean owner = user != null && (user.isAdmin()
                    || (user.isSeller() && agent.getSellerId() == user.getId()));

            if (!visible && !owner) {
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                request.setAttribute("message",
                        "Карточка не опубликована: она ещё не прошла модерацию");
                Web.view(request, response, "error.jsp");
                return;
            }

            // отзывы видны всем, но владелец карточки видит и свою карточку без публикации
            request.setAttribute("agent", agent);
            request.setAttribute("reviews", reviews.publishedForAgent(agent.getId()));
            request.setAttribute("owner", Boolean.valueOf(
                    user != null && agent.getSellerId() == user.getId()));
            Web.view(request, response, "agent.jsp");
        } catch (SQLException e) {
            throw new ServletException("Ошибка загрузки карточки", e);
        } catch (AppException e) {
            throw new ServletException("Ошибка данных карточки", e);
        }
    }
}
