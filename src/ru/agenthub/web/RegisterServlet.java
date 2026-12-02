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

/** БП-1. Регистрация покупателя или продавца. */
@WebServlet("/register")
public class RegisterServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final AuthService auth = new AuthService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (Web.currentUser(request) != null) {
            Web.redirect(response, request.getContextPath() + "/catalog");
            return;
        }
        Web.view(request, response, "register.jsp");
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String email = Web.param(request, "email");
        String fullName = Web.param(request, "fullName");
        String role = Web.param(request, "role");
        String company = Web.param(request, "company");
        try {
            User user = auth.register(email, request.getParameter("password"), fullName, role,
                    company);
            request.getSession().setAttribute(Web.SESSION_USER, user);
            Web.flash(request, "Аккаунт создан. Добро пожаловать, " + user.getFullName() + "!");
            Web.redirect(response, request.getContextPath()
                    + (user.isSeller() ? "/seller" : "/catalog"));
        } catch (AppException e) {
            request.setAttribute("error", e.getMessage());
            request.setAttribute("email", email);
            request.setAttribute("fullName", fullName);
            request.setAttribute("role", role);
            request.setAttribute("company", company);
            Web.view(request, response, "register.jsp");
        } catch (SQLException e) {
            throw new ServletException("Ошибка регистрации", e);
        }
    }
}
