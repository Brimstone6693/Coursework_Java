package ru.agenthub.web;

import java.io.IOException;
import java.net.URLEncoder;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import ru.agenthub.entity.User;

/**
 * Защита закрытых разделов: без входа пользователь уходит на страницу входа,
 * а после входа возвращается туда, куда шёл.
 */
public class AuthFilter implements Filter {

    @Override
    public void init(FilterConfig filterConfig) {
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        User user = Web.currentUser(httpRequest);
        if (user != null) {
            chain.doFilter(request, response);
            return;
        }

        String target = httpRequest.getRequestURI().substring(
                httpRequest.getContextPath().length());
        String query = httpRequest.getQueryString();
        if (query != null && !query.isEmpty()) {
            target = target + "?" + query;
        }
        String next = URLEncoder.encode(target, "UTF-8");
        httpResponse.sendRedirect(httpRequest.getContextPath() + "/login?next=" + next);
    }

    @Override
    public void destroy() {
    }
}
