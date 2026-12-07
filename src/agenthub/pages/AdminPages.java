package agenthub.pages;

import agenthub.db.Db;
import agenthub.db.Values;
import agenthub.service.ModerationService;
import agenthub.service.ReviewService;
import agenthub.util.AppException;
import agenthub.web.Auth;
import agenthub.web.Html;
import agenthub.web.Web;
import com.sun.net.httpserver.HttpExchange;

import java.util.List;
import java.util.Map;

/** БП-2, БП-3, БП-7: админ-панель — три очереди модерации и журнал действий. */
public final class AdminPages {

    private AdminPages() {
    }

    public static void show(HttpExchange exchange) throws Exception {
        Map<String, Object> user = Auth.currentUser(exchange);
        if (!Auth.isAdmin(user)) {
            Web.sendHtml(exchange, 403, Html.page("Доступ запрещён", user, "",
                    "<div class='card empty'><h2>Доступ только для администратора</h2>"
                    + "<p class='hint'>Войдите как admin@agenthub.ru / admin123</p></div>"));
            return;
        }

        Map<String, String> params = Web.params(exchange);
        String tab = Web.trim(params.get("tab"));
        if (tab.isEmpty()) {
            tab = "verify";
        }

        List<Map<String, Object>> sellers = ModerationService.pendingSellers();
        List<Map<String, Object>> agents = ModerationService.pendingAgents();
        List<Map<String, Object>> reviews = ReviewService.pending();

        StringBuilder content = new StringBuilder();
        if ("verify".equals(tab)) {
            content.append("<div class='card'><div class='panel-head'>"
                    + "<h3>Заявки на верификацию</h3></div>");
            if (sellers.isEmpty()) {
                content.append("<div class='empty'>Очередь пуста</div>");
            } else {
                content.append("<table class='tbl'><thead><tr><th>Продавец</th>"
                        + "<th>Компания</th><th>ИНН</th><th></th></tr></thead><tbody>");
                for (Map<String, Object> seller : sellers) {
                    content.append("<tr><td><b>")
                            .append(Html.esc(Values.str(seller, "full_name")))
                            .append("</b><div class='hint'>")
                            .append(Html.esc(Values.str(seller, "email")))
                            .append("</div></td><td>")
                            .append(Html.esc(Values.str(seller, "company")))
                            .append("</td><td class='hint'>")
                            .append(Html.esc(Values.str(seller, "inn")))
                            .append("</td><td class='right'>")
                            .append(decisionForm("verify", "sellerId", Values.num(seller, "id"),
                                    false))
                            .append("</td></tr>");
                }
                content.append("</tbody></table>");
            }
            content.append("</div>");
        }

        if ("agents".equals(tab)) {
            content.append("<div class='card'><div class='panel-head'>"
                    + "<h3>Карточки на модерации</h3></div>");
            if (agents.isEmpty()) {
                content.append("<div class='empty'>Очередь пуста</div>");
            } else {
                content.append("<table class='tbl'><thead><tr><th>Карточка</th>"
                        + "<th>Продавец</th><th>Цена</th><th></th></tr></thead><tbody>");
                for (Map<String, Object> agent : agents) {
                    content.append("<tr><td><b>")
                            .append(Html.esc(Values.str(agent, "title")))
                            .append("</b><div class='hint'>")
                            .append(Html.esc(Values.str(agent, "category")))
                            .append("</div><div class='hint' style='max-width:420px'>")
                            .append(Html.esc(Values.str(agent, "description")))
                            .append("</div></td><td class='hint'>")
                            .append(Html.esc(Values.str(agent, "seller_name")))
                            .append("</td><td>").append(Html.money(Values.dec(agent, "price")))
                            .append("</td><td class='right'>")
                            .append(decisionForm("agent", "agentId", Values.num(agent, "id"), true))
                            .append("</td></tr>");
                }
                content.append("</tbody></table>");
            }
            content.append("</div>");
        }

        if ("reviews".equals(tab)) {
            content.append("<div class='card'><div class='panel-head'>"
                    + "<h3>Отзывы на модерации</h3></div>");
            if (reviews.isEmpty()) {
                content.append("<div class='empty'>Очередь пуста</div>");
            } else {
                content.append("<table class='tbl'><thead><tr><th>Отзыв</th><th>Агент</th>"
                        + "<th>Оценка</th><th></th></tr></thead><tbody>");
                for (Map<String, Object> review : reviews) {
                    content.append("<tr><td><b>")
                            .append(Html.esc(Values.str(review, "buyer_name")))
                            .append("</b><div class='hint'>")
                            .append(Html.esc(Values.str(review, "comment")))
                            .append("</div></td><td class='hint'>")
                            .append(Html.esc(Values.str(review, "agent_title")))
                            .append("</td><td>").append(Html.stars(Values.num(review, "rating")))
                            .append("</td><td class='right'>")
                            .append(decisionForm("review", "reviewId",
                                    Values.num(review, "id"), false))
                            .append("</td></tr>");
                }
                content.append("</tbody></table>");
            }
            content.append("</div>");
        }

        String body = "<div class='page-head'><div><h1>Админ-панель</h1>"
                + "<p class='sub'>Верификация продавцов, модерация карточек и отзывов.</p>"
                + "</div></div><div class='tabs'>"
                + tabLink("verify", "Верификация", sellers.size(), tab)
                + tabLink("agents", "Карточки", agents.size(), tab)
                + tabLink("reviews", "Отзывы", reviews.size(), tab)
                + "</div>" + content + auditBlock();

        Web.sendHtml(exchange, 200, Html.page("Админ-панель", user, "admin", body));
    }

    private static String tabLink(String key, String label, int count, String active) {
        return "<a href='/admin?tab=" + key + "'" + (key.equals(active) ? " class='on'" : "")
                + ">" + label + "<span class='count'>" + count + "</span></a>";
    }

    /** Кнопки решения в одной форме: отправляется та, по которой щёлкнули. */
    private static String decisionForm(String type, String idName, int id, boolean withComment) {
        return "<form method='post' action='/admin' class='actions'>"
                + "<input type='hidden' name='" + idName + "' value='" + id + "'>"
                + (withComment ? "<input class='field sm' name='comment'"
                        + " placeholder='Комментарий' style='width:150px'>" : "")
                + "<button class='btn sm danger' name='action' value='" + type + "-reject'>"
                + "Отклонить</button>"
                + "<button class='btn sm green' name='action' value='" + type + "-approve'>"
                + "Одобрить</button></form>";
    }

    private static String auditBlock() throws Exception {
        List<Map<String, Object>> log = Db.rows("SELECT l.*, u.full_name AS actor"
                + " FROM audit_log l LEFT JOIN users u ON u.id = l.actor_id"
                + " ORDER BY l.id DESC LIMIT 12");
        StringBuilder html = new StringBuilder();
        for (Map<String, Object> record : log) {
            html.append("<div class='log'><b>")
                    .append(Html.esc(Values.str(record, "action")))
                    .append("</b> <span class='hint'>")
                    .append(Html.esc(Values.str(record, "actor"))).append(" · ")
                    .append(Html.esc(Values.str(record, "details"))).append(" · ")
                    .append(Html.fmtDateTime(Values.date(record, "created_at")))
                    .append("</span></div>");
        }
        return "<div class='card' style='margin-top:18px'><div class='panel-head'>"
                + "<h3>Журнал действий</h3><span class='hint'>audit_log</span></div>"
                + "<div class='panel'>" + html + "</div></div>";
    }

    public static void action(HttpExchange exchange) throws Exception {
        Map<String, Object> user = Auth.currentUser(exchange);
        Map<String, String> params = Web.params(exchange);
        String action = params.get("action");
        int adminId = Values.num(user, "id");

        if (!Auth.isAdmin(user)) {
            Web.redirect(exchange, "/catalog", null,
                    "Действие доступно только администратору");
            return;
        }

        try {
            if (action != null && action.startsWith("verify-")) {
                ModerationService.decideSeller(Web.intParam(params, "sellerId", 0), adminId,
                        "verify-approve".equals(action), params.get("comment"));
                Web.redirect(exchange, "/admin?tab=verify",
                        "verify-approve".equals(action)
                                ? "Продавец верифицирован" : "Заявка отклонена", null);
                return;
            }
            if (action != null && action.startsWith("agent-")) {
                ModerationService.decideAgent(Web.intParam(params, "agentId", 0), adminId,
                        "agent-approve".equals(action), params.get("comment"));
                Web.redirect(exchange, "/admin?tab=agents",
                        "agent-approve".equals(action)
                                ? "Карточка опубликована в каталоге" : "Карточка отклонена", null);
                return;
            }
            if (action != null && action.startsWith("review-")) {
                ReviewService.moderate(Web.intParam(params, "reviewId", 0), adminId,
                        "review-approve".equals(action));
                Web.redirect(exchange, "/admin?tab=reviews",
                        "review-approve".equals(action)
                                ? "Отзыв опубликован, рейтинг пересчитан" : "Отзыв отклонён",
                        null);
                return;
            }
            Web.redirect(exchange, "/admin");
        } catch (AppException e) {
            String tab = action == null ? "verify"
                    : action.startsWith("agent-") ? "agents"
                    : action.startsWith("review-") ? "reviews" : "verify";
            Web.redirect(exchange, "/admin?tab=" + tab, null, e.getMessage());
        }
    }
}
