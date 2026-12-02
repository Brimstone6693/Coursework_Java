package ru.agenthub.web;

import java.io.IOException;
import java.sql.SQLException;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import ru.agenthub.entity.User;
import ru.agenthub.service.AuthService;
import ru.agenthub.util.AppException;

/** БП-1. Вход в систему. */
@WebServlet("/login")
public class LoginServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final AuthService auth = new AuthService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (Web.currentUser(request) != null) {
            Web.redirect(response, request.getContextPath() + "/catalog");
            return;
        }
        request.setAttribute("next", Web.safeNext(Web.param(request, "next"), "/catalog"));
        Web.view(request, response, "login.jsp");
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String email = Web.param(request, "email");
        String next = Web.safeNext(Web.param(request, "next"), "/catalog");
        try {
            User user = auth.login(email, request.getParameter("password"));
            request.getSession().setAttribute(Web.SESSION_USER, user);
            Web.flash(request, "Вы вошли как " + user.getFullName());
            Web.redirect(response, request.getContextPath() + next);
        } catch (AppException e) {
            request.setAttribute("error", e.getMessage());
            request.setAttribute("email", email);
            request.setAttribute("next", next);
            Web.view(request, response, "login.jsp");
        } catch (SQLException e) {
            throw new ServletException("Ошибка входа", e);
        }
    }
}
