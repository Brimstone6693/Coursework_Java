package ru.agenthub.web;

import java.sql.SQLException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import javax.servlet.ServletContext;
import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;
import javax.servlet.annotation.WebListener;
import ru.agenthub.db.Db;
import ru.agenthub.service.SandboxService;

/**
 * Запуск и остановка приложения.
 *
 * При старте: подключение к БД, демо-данные (если база пустая) и планировщик,
 * который закрывает просроченные сессии песочницы. Планировщик — это и есть
 * «автоматическая» часть БП-5: лимит соблюдается, даже если вкладку закрыли.
 */
@WebListener
public class AppListener implements ServletContextListener {

    private ScheduledExecutorService scheduler;

    @Override
    public void contextInitialized(ServletContextEvent event) {
        ServletContext context = event.getServletContext();
        // системные свойства важнее web.xml: удобно для тестового запуска
        String url = System.getProperty("agenthub.db.url",
                initParam(context, "dbUrl", Db.DEFAULT_URL));
        String user = System.getProperty("agenthub.db.user",
                initParam(context, "dbUser", Db.DEFAULT_USER));
        String password = System.getProperty("agenthub.db.password",
                initParam(context, "dbPassword", Db.DEFAULT_PASSWORD));

        try {
            Db.init(url, user, password);
            context.log("AgentHub: подключение к БД установлено (" + url + ")");
        } catch (SQLException e) {
            context.log("AgentHub: НЕ УДАЛОСЬ подключиться к БД: " + e.getMessage(), e);
            throw new IllegalStateException("Нет подключения к базе данных", e);
        }

        try {
            boolean seeded = new DemoData().seedIfEmpty();
            context.log(seeded
                    ? "AgentHub: база пустая — созданы демонстрационные данные"
                    : "AgentHub: данные уже есть, демо-заполнение пропущено");
        } catch (Exception e) {
            context.log("AgentHub: ошибка при создании демо-данных: " + e.getMessage(), e);
        }

        scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "sandbox-expiry");
            thread.setDaemon(true);
            return thread;
        });
        scheduler.scheduleWithFixedDelay(() -> {
            try {
                int closed = new SandboxService().closeExpired();
                if (closed > 0) {
                    context.log("AgentHub: автоматически закрыто сессий песочницы: " + closed);
                }
            } catch (SQLException e) {
                context.log("AgentHub: ошибка при закрытии сессий песочницы", e);
            }
        }, 30, 60, TimeUnit.SECONDS);

        context.log("AgentHub: планировщик закрытия сессий песочницы запущен");
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
        Db.shutdown();
        event.getServletContext().log("AgentHub: приложение остановлено");
    }

    private String initParam(ServletContext context, String name, String fallback) {
        String value = context.getInitParameter(name);
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }
}
