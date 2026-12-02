package ru.agenthub.web;

import java.io.IOException;
import java.util.List;
import javax.servlet.RequestDispatcher;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import ru.agenthub.entity.User;
import ru.agenthub.util.Validators;

/** Вспомогательные методы сервлетов: параметры, сессия, сообщения, переходы. */
public final class Web {

    public static final String SESSION_USER = "user";

    private Web() {
    }

    public static String param(HttpServletRequest request, String name) {
        return Validators.trim(request.getParameter(name));
    }

    public static int intParam(HttpServletRequest request, String name, int defaultValue) {
        try {
            return Integer.parseInt(param(request, name));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public static Integer nullableIntParam(HttpServletRequest request, String name) {
        String raw = param(request, name);
        if (raw.isEmpty()) {
            return null;
        }
        try {
            return Integer.valueOf(raw);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static User currentUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session == null ? null : (User) session.getAttribute(SESSION_USER);
    }

    /** Запоминает сообщение об успехе до следующего запроса. */
    public static void flash(HttpServletRequest request, String message) {
        request.getSession().setAttribute("flash", message);
    }

    /** Запоминает сообщение об ошибке до следующего запроса. */
    public static void flashError(HttpServletRequest request, String message) {
        request.getSession().setAttribute("flashError", message);
    }

    /** Переносит сообщения из сессии в атрибуты запроса и очищает сессию. */
    @SuppressWarnings("unchecked")
    public static void exposeFlash(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return;
        }
        Object flash = session.getAttribute("flash");
        if (flash != null) {
            request.setAttribute("flash", flash);
            session.removeAttribute("flash");
        }
        Object error = session.getAttribute("flashError");
        if (error != null) {
            request.setAttribute("flashError", error);
            session.removeAttribute("flashError");
        }
    }

    /** Показывает JSP из /WEB-INF/views. */
    public static void view(HttpServletRequest request, HttpServletResponse response, String name)
            throws ServletException, IOException {
        exposeFlash(request);
        RequestDispatcher dispatcher = request.getRequestDispatcher("/WEB-INF/views/" + name);
        dispatcher.forward(request, response);
    }

    public static void redirect(HttpServletResponse response, String path) throws IOException {
        response.sendRedirect(response.encodeRedirectURL(path));
    }

    /** Безопасный адрес возврата: только внутренние пути. */
    public static String safeNext(String next, String fallback) {
        if (next == null || next.isEmpty() || !next.startsWith("/") || next.startsWith("//")) {
            return fallback;
        }
        return next;
    }

    public static void requireAdmin(User user) throws ServletException {
        if (user == null || !user.isAdmin()) {
            throw new ServletException("Доступ только для администратора");
        }
    }

    public static <T> T first(List<T> list) {
        return list == null || list.isEmpty() ? null : list.get(0);
    }
}
