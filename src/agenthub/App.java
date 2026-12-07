package agenthub;

import agenthub.db.Db;
import agenthub.pages.AdminPages;
import agenthub.pages.AuthPages;
import agenthub.pages.CatalogPages;
import agenthub.pages.OrderPages;
import agenthub.pages.SandboxPages;
import agenthub.pages.SellerPages;
import agenthub.service.DemoData;
import agenthub.service.SandboxService;
import agenthub.web.Auth;
import agenthub.web.Html;
import agenthub.web.Web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.net.InetSocketAddress;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * AgentHub — маркетплейс ИИ-агентов.
 *
 * Точка входа: подключение к базе, демо-данные, планировщик и встроенный
 * HTTP-сервер из JDK. Приложение не требует Tomcat и других библиотек,
 * кроме JDBC-драйвера MySQL.
 *
 * Маршруты:
 *   /catalog, /agent          каталог и карточка агента   (БП-4)
 *   /login, /register, /logout регистрация и вход          (БП-1)
 *   /sandbox                  песочница                    (БП-5)
 *   /checkout, /orders        заказ, оплата, отзывы        (БП-6, БП-7)
 *   /seller                   кабинет продавца             (БП-2, БП-3)
 *   /admin                    модерация                    (БП-2, БП-3, БП-7)
 */
public final class App {

    private App() {
    }

    public static void main(String[] args) throws Exception {
        Db.connect();
        DemoData.seedIfEmpty();
        startSandboxCleanup();

        HttpServer server = HttpServer.create(new InetSocketAddress(Config.PORT), 0);
        server.createContext("/", App::route);
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();

        System.out.println();
        System.out.println("AgentHub запущен: http://localhost:" + Config.PORT + "/");
        System.out.println("База данных: " + Config.DB_URL);
        System.out.println("Демо-вход: buyer@agenthub.ru / buyer123, "
                + "seller@agenthub.ru / seller123, admin@agenthub.ru / admin123");
        System.out.println("Остановить: Ctrl+C");
    }

    /**
     * БП-5: раз в минуту закрываем просроченные сессии песочницы.
     * Без этого лимит соблюдался бы только пока открыта вкладка.
     */
    private static void startSandboxCleanup() {
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "sandbox-cleanup");
            thread.setDaemon(true);
            return thread;
        });
        scheduler.scheduleAtFixedRate(() -> {
            try {
                SandboxService.closeExpired();
            } catch (Exception e) {
                System.out.println("Очистка песочницы: " + e.getMessage());
            }
        }, 30, 60, TimeUnit.SECONDS);
    }

    private static void route(HttpExchange exchange) {
        try {
            String path = exchange.getRequestURI().getPath();
            boolean post = "POST".equals(exchange.getRequestMethod());

            if ("/".equals(path)) {
                Web.redirect(exchange, "/catalog");
            } else if ("/catalog".equals(path)) {
                CatalogPages.catalog(exchange);
            } else if ("/agent".equals(path)) {
                CatalogPages.agent(exchange);
            } else if ("/login".equals(path)) {
                if (post) {
                    AuthPages.login(exchange);
                } else {
                    AuthPages.loginForm(exchange);
                }
            } else if ("/register".equals(path)) {
                if (post) {
                    AuthPages.register(exchange);
                } else {
                    AuthPages.registerForm(exchange);
                }
            } else if ("/logout".equals(path)) {
                AuthPages.logout(exchange);
            } else if ("/orders".equals(path)) {
                if (Auth.requireUser(exchange, "/orders") != null) {
                    if (post) {
                        OrderPages.action(exchange);
                    } else {
                        OrderPages.orders(exchange);
                    }
                }
            } else if ("/checkout".equals(path)) {
                if (Auth.requireUser(exchange, "/checkout") != null) {
                    if (post) {
                        OrderPages.pay(exchange);
                    } else {
                        OrderPages.checkout(exchange);
                    }
                }
            } else if ("/sandbox".equals(path)) {
                if (Auth.requireUser(exchange, "/sandbox") != null) {
                    if (post) {
                        SandboxPages.send(exchange);
                    } else {
                        SandboxPages.show(exchange);
                    }
                }
            } else if ("/seller".equals(path)) {
                if (Auth.requireUser(exchange, "/seller") != null) {
                    if (post) {
                        SellerPages.action(exchange);
                    } else {
                        SellerPages.show(exchange);
                    }
                }
            } else if ("/admin".equals(path)) {
                if (Auth.requireUser(exchange, "/admin") != null) {
                    if (post) {
                        AdminPages.action(exchange);
                    } else {
                        AdminPages.show(exchange);
                    }
                }
            } else {
                CatalogPages.notFound(exchange);
            }
        } catch (Exception e) {
            e.printStackTrace();
            try {
                Web.sendHtml(exchange, 500, Html.page("Ошибка", null, "",
                        "<div class='card panel'><h1>Ошибка сервера</h1>"
                        + "<p class='hint'>" + Html.esc(String.valueOf(e.getMessage()))
                        + "</p></div>"));
            } catch (Exception ignored) {
                // ответ уже отправлен
            }
        } finally {
            exchange.close();
        }
    }
}
