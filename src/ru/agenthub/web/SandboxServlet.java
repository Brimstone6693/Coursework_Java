package ru.agenthub.web;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import ru.agenthub.entity.SandboxSession;
import ru.agenthub.entity.User;
import ru.agenthub.service.CatalogService;
import ru.agenthub.service.SandboxService;
import ru.agenthub.util.AppException;

/**
 * БП-5. Песочница: открытие сессии, запросы к агенту, лимиты и закрытие.
 */
@WebServlet("/sandbox")
public class SandboxServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final SandboxService sandbox = new SandboxService();
    private final CatalogService catalog = new CatalogService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User user = Web.currentUser(request);
        int sessionId = Web.intParam(request, "session", 0);
        int agentId = Web.intParam(request, "agentId", 0);

        try {
            SandboxSession session;
            if (sessionId > 0) {
                session = sandbox.find(sessionId, user.getId());
            } else if (agentId > 0) {
                session = sandbox.open(user.getId(), agentId);
                Web.redirect(response, request.getContextPath()
                        + "/sandbox?session=" + session.getId());
                return;
            } else {
                session = sandbox.latestForUser(user.getId());
                if (session == null) {
                    Web.flashError(request, "Сначала выберите агента для тестирования");
                    Web.redirect(response, request.getContextPath() + "/catalog");
                    return;
                }
                Web.redirect(response, request.getContextPath()
                        + "/sandbox?session=" + session.getId());
                return;
            }
            showPage(request, response, session, user);
        } catch (AppException e) {
            Web.flashError(request, e.getMessage());
            Web.redirect(response, request.getContextPath() + "/catalog");
        } catch (SQLException e) {
            throw new ServletException("Ошибка песочницы", e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User user = Web.currentUser(request);
        int sessionId = Web.intParam(request, "session", 0);
        String action = Web.param(request, "action");

        try {
            if ("send".equals(action)) {
                String message = Web.param(request, "message");
                String reply = sandbox.send(sessionId, user.getId(), message);
                List<ChatMessage> messages = chat(request, sessionId);
                messages.add(new ChatMessage("me", message, now()));
                messages.add(new ChatMessage("bot", reply, now()));
                SandboxSession session = sandbox.find(sessionId, user.getId());
                request.setAttribute("reply", reply);
                showPage(request, response, session, user);
                return;
            }
            if ("close".equals(action)) {
                sandbox.closeByUser(sessionId, user.getId());
                Web.flash(request, "Сессия завершена");
                Web.redirect(response, request.getContextPath() + "/sandbox?session=" + sessionId);
                return;
            }
            Web.redirect(response, request.getContextPath() + "/catalog");
        } catch (AppException e) {
            Web.flashError(request, e.getMessage());
            Web.redirect(response, request.getContextPath() + "/sandbox?session=" + sessionId);
        } catch (SQLException e) {
            throw new ServletException("Ошибка обработки запроса в песочнице", e);
        }
    }

    private void showPage(HttpServletRequest request, HttpServletResponse response,
                          SandboxSession session, User user)
            throws ServletException, IOException, SQLException {
        // имя sandboxSession, а не session: session — встроенный объект JSP/EL
        request.setAttribute("sandboxSession", session);
        request.setAttribute("agent", catalog.find(session.getAgentId()));
        request.setAttribute("chat", chat(request, session.getId()));
        request.setAttribute("history", sandboxSessions(user.getId()));
        Web.view(request, response, "sandbox.jsp");
    }

    private List<SandboxSession> sandboxSessions(int userId) throws SQLException {
        return ru.agenthub.db.Db.read(connection ->
                new ru.agenthub.dao.SandboxDao().findByUser(connection, userId));
    }

    @SuppressWarnings("unchecked")
    private List<ChatMessage> chat(HttpServletRequest request, int sessionId) {
        HttpSession session = request.getSession();
        String key = "chat-" + sessionId;
        Object existing = session.getAttribute(key);
        if (existing == null) {
            List<ChatMessage> created = new ArrayList<ChatMessage>();
            created.add(new ChatMessage("bot",
                    "Здравствуйте! Это демонстрационная сессия агента. "
                            + "Задайте вопрос — в рабочем режиме здесь отвечает модель.", now()));
            session.setAttribute(key, created);
            return created;
        }
        return (List<ChatMessage>) existing;
    }

    private String now() {
        return LocalTime.now().format(TIME);
    }
}
