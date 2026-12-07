package agenthub.pages;

import agenthub.Config;
import agenthub.db.Values;
import agenthub.service.CatalogService;
import agenthub.service.SandboxService;
import agenthub.util.AppException;
import agenthub.web.Auth;
import agenthub.web.Html;
import agenthub.web.Web;
import com.sun.net.httpserver.HttpExchange;

import java.util.List;
import java.util.Map;

/** БП-5. Песочница: страница сессии и обработка сообщений. */
public final class SandboxPages {

    private SandboxPages() {
    }

    public static void show(HttpExchange exchange) throws Exception {
        Map<String, Object> user = Auth.currentUser(exchange);
        int userId = Values.num(user, "id");
        Map<String, String> params = Web.params(exchange);
        int sessionId = Web.intParam(params, "session", 0);

        if (sessionId > 0) {
            Map<String, Object> session = SandboxService.find(sessionId, userId);
            if (session == null) {
                CatalogPages.notFound(exchange);
                return;
            }
            render(exchange, user, session);
            return;
        }

        int agentId = Web.intParam(params, "agentId", 0);
        if (agentId == 0) {
            Web.redirect(exchange, "/catalog", null, "Выберите агента для тестирования");
            return;
        }
        Map<String, Object> session = SandboxService.open(userId, agentId);
        Web.redirect(exchange, "/sandbox?session=" + Values.num(session, "id"));
    }

    public static void send(HttpExchange exchange) throws Exception {
        Map<String, Object> user = Auth.currentUser(exchange);
        int userId = Values.num(user, "id");
        Map<String, String> params = Web.params(exchange);
        int sessionId = Web.intParam(params, "session", 0);
        Map<String, Object> session = SandboxService.find(sessionId, userId);
        if (session == null) {
            Web.redirect(exchange, "/catalog", null, "Сессия не найдена");
            return;
        }

        if ("close".equals(params.get("action"))) {
            SandboxService.closeByUser(sessionId);
            Web.redirect(exchange, "/sandbox?session=" + sessionId, "Сессия завершена", null);
            return;
        }

        try {
            SandboxService.send(session, userId, params.get("message"));
        } catch (AppException e) {
            Web.redirect(exchange, "/sandbox?session=" + sessionId, null, e.getMessage());
            return;
        }

        Map<String, Object> updated = SandboxService.find(sessionId, userId);
        if (!"ACTIVE".equals(Values.str(updated, "status"))) {
            Web.redirect(exchange, "/sandbox?session=" + sessionId,
                    "Лимит запросов исчерпан, сессия закрыта", null);
            return;
        }
        Web.redirect(exchange, "/sandbox?session=" + sessionId);
    }

    private static void render(HttpExchange exchange, Map<String, Object> user,
                               Map<String, Object> session) throws Exception {
        int sessionId = Values.num(session, "id");
        Map<String, Object> agent = CatalogService.findAgent(Values.num(session, "agent_id"));
        boolean active = "ACTIVE".equals(Values.str(session, "status"));
        int requests = Values.num(session, "requests_count");
        int maxRequests = Math.max(1, Values.num(session, "max_requests"));
        int percent = Math.min(100, requests * 100 / maxRequests);

        StringBuilder messages = new StringBuilder();
        List<String[]> chat = SandboxService.chat(sessionId);
        synchronized (chat) {
            for (String[] message : chat) {
                boolean mine = "me".equals(message[0]);
                messages.append("<div class='msg").append(mine ? " me" : "").append("'>")
                        .append("<div class='bubble'>").append(Html.esc(message[1]))
                        .append("</div></div>");
            }
        }
        if (messages.length() == 0) {
            messages.append("<div class='msg'><div class='bubble'>Здравствуйте! Это "
                    + "демонстрационная сессия. Задайте вопрос агенту.</div></div>");
        }

        String closed = active ? "" : "<div class='flash err'><b>Сессия закрыта.</b> "
                + "Причина: " + Html.esc(SandboxService.closedReasonText(
                        Values.str(session, "closed_reason")))
                + ". <a href='/sandbox?agentId=" + Values.num(session, "agent_id")
                + "'>Начать новую</a></div>";

        String body = "<div class='page-head'><div><h1>Песочница · "
                + Html.esc(Values.str(agent, "title")) + "</h1>"
                + "<p class='sub'>Тестовый доступ: " + Config.SANDBOX_MINUTES + " минут и "
                + Config.SANDBOX_REQUESTS + " запросов.</p></div><div class='row'>"
                + Html.statusBadge(Values.str(session, "status"))
                + (active ? "<form method='post' action='/sandbox'>"
                    + "<input type='hidden' name='session' value='" + sessionId + "'>"
                    + "<input type='hidden' name='action' value='close'>"
                    + "<button class='btn outline sm'>Завершить</button></form>" : "")
                + "</div></div>" + closed + "<div class='sandbox'><div class='card chat'>"
                + "<div class='chat-log'>" + messages + "</div>"
                + "<form class='chat-input' method='post' action='/sandbox'>"
                + "<input type='hidden' name='session' value='" + sessionId + "'>"
                + "<input type='hidden' name='action' value='send'>"
                + "<input class='field' name='message' maxlength='1000' required "
                + (active ? "" : "disabled ") + "placeholder='Спросите агента…'>"
                + "<button class='btn primary' type='submit'" + (active ? "" : " disabled")
                + ">Отправить</button></form></div>"
                + "<aside class='stack'><div class='card panel'><div class='sect'>"
                + "Лимиты сессии</div><div class='stat'><span>Запросы</span><b>" + requests
                + " / " + maxRequests + "</b></div><div class='bar'><i style='width:"
                + percent + "%'></i></div><div class='stat'><span>Осталось</span><b>"
                + SandboxService.remainText(session) + "</b></div><p class='hint'>"
                + "Просроченные сессии закрываются автоматически.</p></div>"
                + "<div class='card panel'><a class='btn primary block' href='/checkout?agentId="
                + Values.num(agent, "id") + "'>Купить полный доступ</a></div></aside></div>";

        Web.sendHtml(exchange, 200, Html.page("Песочница", user, "catalog", body));
    }
}
