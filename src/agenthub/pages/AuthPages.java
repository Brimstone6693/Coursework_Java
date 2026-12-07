package agenthub.pages;

import agenthub.db.Db;
import agenthub.db.Values;
import agenthub.service.Audit;
import agenthub.util.AppException;
import agenthub.web.Auth;
import agenthub.web.Html;
import agenthub.web.Web;
import com.sun.net.httpserver.HttpExchange;

import java.util.Locale;
import java.util.Map;

/** БП-1. Страницы входа, регистрации и выхода. */
public final class AuthPages {

    private AuthPages() {
    }

    public static void loginForm(HttpExchange exchange) throws Exception {
        showLogin(exchange, null, Web.params(exchange).get("email"));
    }

    private static void showLogin(HttpExchange exchange, String error, String email)
            throws Exception {
        Map<String, String> params = Web.params(exchange);
        String next = Web.safeNext(params.get("next"), "/catalog");
        String body = "<div class='auth'><div class='card panel'>"
                + "<h1>Вход в аккаунт</h1>"
                + "<p class='hint'>Единый вход для покупателей, продавцов и администраторов.</p>"
                + (error == null ? "" : Html.error(error))
                + "<form method='post' action='/login'>"
                + "<input type='hidden' name='next' value='" + Html.esc(next) + "'>"
                + Html.field("E-mail", "email", email, "email")
                + Html.passwordField("Пароль", "password")
                + "<button class='btn primary block' type='submit'>Войти</button></form>"
                + "<p class='hint demo'>Демо-доступы:<br>buyer@agenthub.ru / buyer123<br>"
                + "seller@agenthub.ru / seller123<br>admin@agenthub.ru / admin123</p>"
                + "<p class='hint'><a href='/register'>Создать аккаунт</a></p>"
                + "</div></div>";
        Web.sendHtml(exchange, 200, Html.page("Вход", null, "login", body));
    }

    public static void login(HttpExchange exchange) throws Exception {
        Map<String, String> params = Web.params(exchange);
        String email = Web.trim(params.get("email")).toLowerCase(Locale.ROOT);
        String next = Web.safeNext(params.get("next"), "/catalog");

        Map<String, Object> user = Db.row("SELECT * FROM users WHERE email = ?", email);
        if (user == null || !Auth.checkPassword(params.get("password"),
                Values.str(user, "password_hash"))) {
            showLogin(exchange, "Неверный e-mail или пароль", email);
            return;
        }
        if (Values.flag(user, "is_blocked")) {
            showLogin(exchange, "Аккаунт заблокирован администратором", email);
            return;
        }

        Web.setSessionCookie(exchange, Auth.startSession(Values.num(user, "id")));
        Audit.log(Values.num(user, "id"), "USER_LOGIN", "users", Values.num(user, "id"),
                "Вход в систему");
        Web.redirect(exchange, next, "Вы вошли как " + Values.str(user, "full_name"), null);
    }

    public static void registerForm(HttpExchange exchange) throws Exception {
        showRegister(exchange, null);
    }

    private static void showRegister(HttpExchange exchange, String error) throws Exception {
        Map<String, String> params = Web.params(exchange);
        String body = "<div class='auth'><div class='card panel'>"
                + "<h1>Создание аккаунта</h1>"
                + "<p class='hint'>Покупатель сразу видит каталог. Продавцу нужна верификация.</p>"
                + (error == null ? "" : Html.error(error))
                + "<form method='post' action='/register'>"
                + Html.field("Имя или компания", "fullName", params.get("fullName"), "text")
                + Html.field("E-mail", "email", params.get("email"), "email")
                + Html.passwordField("Пароль (от 6 символов)", "password")
                + "<label class='lbl'>Роль</label><select class='field' name='role'>"
                + "<option value='BUYER'>Покупатель</option>"
                + "<option value='SELLER'"
                + ("SELLER".equals(params.get("role")) ? " selected" : "") + ">Продавец</option>"
                + "</select>"
                + "<button class='btn primary block' type='submit'>Зарегистрироваться</button>"
                + "</form><p class='hint'><a href='/login'>Уже есть аккаунт</a></p>"
                + "</div></div>";
        Web.sendHtml(exchange, 200, Html.page("Регистрация", null, "register", body));
    }

    public static void register(HttpExchange exchange) throws Exception {
        Map<String, String> params = Web.params(exchange);
        String email = Web.trim(params.get("email")).toLowerCase(Locale.ROOT);
        String name = Web.trim(params.get("fullName"));
        String password = params.get("password");
        String role = "SELLER".equals(params.get("role")) ? "SELLER" : "BUYER";

        try {
            if (!email.matches("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+")) {
                throw new AppException("Некорректный e-mail");
            }
            if (password == null || password.length() < 6) {
                throw new AppException("Пароль должен быть не короче 6 символов");
            }
            if (name.isEmpty()) {
                throw new AppException("Укажите имя");
            }
            if (Db.row("SELECT id FROM users WHERE email = ?", email) != null) {
                throw new AppException("Пользователь с таким e-mail уже есть");
            }

            int id = Db.insert("INSERT INTO users (email, password_hash, role,"
                            + " seller_verification_status, full_name) VALUES (?, ?, ?, ?, ?)",
                    email, Auth.hashPassword(password), role,
                    "SELLER".equals(role) ? "NOT_SUBMITTED" : null, name);
            Audit.log(id, "USER_REGISTERED", "users", id,
                    "Регистрация: " + email + ", роль " + role);
            Web.setSessionCookie(exchange, Auth.startSession(id));

            if ("SELLER".equals(role)) {
                Web.redirect(exchange, "/seller",
                        "Аккаунт создан. Заполните заявку на верификацию.", null);
            } else {
                Web.redirect(exchange, "/catalog", "Добро пожаловать, " + name + "!", null);
            }
        } catch (AppException e) {
            showRegister(exchange, e.getMessage());
        }
    }

    public static void logout(HttpExchange exchange) throws Exception {
        Auth.stopSession(Web.cookie(exchange));
        Web.redirect(exchange, "/catalog");
    }
}
