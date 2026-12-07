package agenthub.web;

import com.sun.net.httpserver.HttpExchange;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Транспортный слой: разбор параметров, отправка HTML и перенаправлений, cookies.
 * Здесь нет ни бизнес-логики, ни вёрстки.
 */
public final class Web {

    private static final String COOKIE_NAME = "AGENTHUB_SID";

    /**
     * Разобранные параметры запроса.
     *
     * Тело POST можно прочитать только один раз: повторное чтение выбрасывает
     * IOException "Stream is closed". Поэтому результат запоминается для запроса —
     * страницы могут безопасно вызывать params() несколько раз (например,
     * когда после ошибки нужно снова показать форму с заполненными полями).
     * Ключ слабый: запись исчезает вместе с объектом запроса.
     */
    private static final Map<HttpExchange, Map<String, String>> CACHE =
            Collections.synchronizedMap(new WeakHashMap<HttpExchange, Map<String, String>>());

    private Web() {
    }

    /** Параметры запроса: сначала из строки запроса, затем из тела POST. */
    public static Map<String, String> params(HttpExchange exchange) throws IOException {
        Map<String, String> cached = CACHE.get(exchange);
        if (cached != null) {
            return cached;
        }

        Map<String, String> result = new LinkedHashMap<String, String>();
        String query = exchange.getRequestURI().getRawQuery();
        if (query != null) {
            parseInto(result, query);
        }
        if ("POST".equals(exchange.getRequestMethod())) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            try (InputStream in = exchange.getRequestBody()) {
                byte[] chunk = new byte[4096];
                int read;
                while ((read = in.read(chunk)) > 0) {
                    buffer.write(chunk, 0, read);
                }
            }
            parseInto(result, new String(buffer.toByteArray(), StandardCharsets.UTF_8));
        }
        CACHE.put(exchange, result);
        return result;
    }

    public static void parseInto(Map<String, String> map, String raw) {
        for (String pair : raw.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }
            String[] parts = pair.split("=", 2);
            try {
                String key = URLDecoder.decode(parts[0], "UTF-8");
                String value = parts.length > 1 ? URLDecoder.decode(parts[1], "UTF-8") : "";
                map.put(key, value);
            } catch (Exception ignored) {
                // битый параметр просто пропускаем
            }
        }
    }

    public static String enc(String value) {
        try {
            return URLEncoder.encode(value == null ? "" : value, "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    public static int intParam(Map<String, String> params, String name, int fallback) {
        try {
            return Integer.parseInt(params.get(name));
        } catch (Exception e) {
            return fallback;
        }
    }

    /** Отправляет HTML и подставляет сообщения из ?msg= и ?err=. */
    public static void sendHtml(HttpExchange exchange, int status, String html) throws IOException {
        String flash = flashFromQuery(exchange);
        if (!flash.isEmpty()) {
            html = html.replace("<div class='wrap page'>", "<div class='wrap page'>" + flash);
        }
        byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static String flashFromQuery(HttpExchange exchange) {
        String raw = exchange.getRequestURI().getRawQuery();
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        Map<String, String> query = new LinkedHashMap<String, String>();
        parseInto(query, raw);
        StringBuilder html = new StringBuilder();
        String message = query.get("msg");
        String error = query.get("err");
        if (message != null && !message.isEmpty()) {
            html.append("<div class='flash ok'>").append(Html.esc(message)).append("</div>");
        }
        if (error != null && !error.isEmpty()) {
            html.append("<div class='flash err'>").append(Html.esc(error)).append("</div>");
        }
        return html.toString();
    }

    public static void redirect(HttpExchange exchange, String location) throws IOException {
        exchange.getResponseHeaders().set("Location", location);
        exchange.sendResponseHeaders(302, -1);
    }

    public static void redirect(HttpExchange exchange, String location, String message,
                                String error) throws IOException {
        StringBuilder url = new StringBuilder(location);
        char separator = location.contains("?") ? '&' : '?';
        if (message != null && !message.isEmpty()) {
            url.append(separator).append("msg=").append(enc(message));
            separator = '&';
        }
        if (error != null && !error.isEmpty()) {
            url.append(separator).append("err=").append(enc(error));
        }
        redirect(exchange, url.toString());
    }

    public static String cookie(HttpExchange exchange) {
        String header = exchange.getRequestHeaders().getFirst("Cookie");
        if (header == null) {
            return null;
        }
        for (String part : header.split(";")) {
            String[] pair = part.trim().split("=", 2);
            if (pair.length == 2 && COOKIE_NAME.equals(pair[0])) {
                return pair[1];
            }
        }
        return null;
    }

    public static void setSessionCookie(HttpExchange exchange, String sessionId) {
        exchange.getResponseHeaders().add("Set-Cookie",
                COOKIE_NAME + "=" + sessionId + "; Path=/; HttpOnly");
    }

    public static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    public static String firstLetter(String value) {
        String text = trim(value);
        return text.isEmpty() ? "?" : text.substring(0, 1).toUpperCase(Locale.ROOT);
    }

    public static String shorten(String value, int max) {
        String text = value == null ? "" : value;
        return text.length() <= max ? text : text.substring(0, max) + "…";
    }

    /** Безопасный адрес возврата после входа: только внутренние пути. */
    public static String safeNext(String next, String fallback) {
        if (next == null || !next.startsWith("/") || next.startsWith("//")) {
            return fallback;
        }
        return next;
    }
}
