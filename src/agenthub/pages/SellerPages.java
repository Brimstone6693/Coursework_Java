package agenthub.pages;

import agenthub.db.Db;
import agenthub.db.Values;
import agenthub.service.SellerService;
import agenthub.util.AppException;
import agenthub.web.Auth;
import agenthub.web.Html;
import agenthub.web.Web;
import com.sun.net.httpserver.HttpExchange;

import java.util.List;
import java.util.Map;

/** БП-2 и БП-3: кабинет продавца — верификация и карточки агентов. */
public final class SellerPages {

    private SellerPages() {
    }

    public static void show(HttpExchange exchange) throws Exception {
        Map<String, Object> user = Auth.currentUser(exchange);
        if (!Auth.isSeller(user)) {
            Web.redirect(exchange, "/catalog", null,
                    "Кабинет продавца доступен только продавцу");
            return;
        }
        user = Db.required("SELECT * FROM users WHERE id = ?", Values.num(user, "id"));

        List<Map<String, Object>> agents = SellerService.agents(Values.num(user, "id"));
        boolean verified = "APPROVED".equals(Values.str(user, "seller_verification_status"));

        String createForm = verified
                ? "<form method='post' action='/seller' class='stack'>"
                  + "<input type='hidden' name='action' value='create-agent'>"
                  + Html.field("Название", "title", "", "text")
                  + "<label class='lbl'>Описание</label>"
                  + "<textarea class='field' name='description' required "
                  + "placeholder='Что делает агент'></textarea>"
                  + Html.field("Категория", "category", "", "text")
                  + "<label class='lbl'>Модель оплаты</label>"
                  + "<select class='field' name='priceModel'>"
                  + "<option value='SUBSCRIPTION'>Подписка</option>"
                  + "<option value='ONE_TIME'>Разово</option>"
                  + "<option value='PER_REQUEST'>За запрос</option></select>"
                  + Html.field("Цена, ₽", "price", "4900", "number")
                  + "<button class='btn primary'>Создать и отправить на модерацию</button></form>"
                : "<p class='hint'>Создание карточек доступно после верификации.</p>";

        StringBuilder rows = new StringBuilder();
        for (Map<String, Object> agent : agents) {
            int agentId = Values.num(agent, "id");
            String moderation = Values.str(agent, "moderation_status");
            rows.append("<tr><td><a href='/agent?id=").append(agentId).append("'><b>")
                    .append(Html.esc(Values.str(agent, "title"))).append("</b></a>")
                    .append("<div class='hint'>")
                    .append(Html.esc(Values.str(agent, "category"))).append("</div>")
                    .append(Values.str(agent, "moderation_comment").isEmpty() ? ""
                            : "<div class='hint red'>Модератор: "
                              + Html.esc(Values.str(agent, "moderation_comment")) + "</div>")
                    .append("</td><td>").append(Html.money(Values.dec(agent, "price")))
                    .append("</td><td>").append(Html.moderationBadge(moderation))
                    .append("</td><td class='hint'>")
                    .append(Values.flag(agent, "is_published") ? "опубликована" : "скрыта")
                    .append("</td><td>");
            if ("DRAFT".equals(moderation) || "REJECTED".equals(moderation)) {
                rows.append("<form method='post' action='/seller' class='actions'>")
                        .append("<input type='hidden' name='action' value='submit-agent'>")
                        .append("<input type='hidden' name='agentId' value='").append(agentId)
                        .append("'><button class='btn sm outline'>На модерацию</button></form>");
            }
            rows.append("</td></tr>");
        }

        String body = "<div class='page-head'><div><h1>Кабинет продавца</h1>"
                + "<p class='sub'>Верификация и карточки агентов.</p></div></div>"
                + "<div class='kpi-row'>" + Html.kpi("Карточек", String.valueOf(agents.size()))
                + Html.kpi("Выручка", Html.money(SellerService.revenue(Values.num(user, "id"))))
                + Html.kpi("Статус", Html.verificationLabel(
                        Values.str(user, "seller_verification_status")))
                + "</div><div class='split'><div class='card panel'><div class='sect'>"
                + "Верификация продавца</div>" + verificationBlock(user)
                + "</div><div class='card panel'><div class='sect'>Новая карточка</div>"
                + createForm + "</div></div>"
                + "<div class='card'><div class='panel-head'><h3>Мои карточки</h3></div>"
                + (agents.isEmpty() ? "<div class='empty'>Карточек пока нет</div>"
                    : "<table class='tbl'><thead><tr><th>Агент</th><th>Цена</th>"
                      + "<th>Статус</th><th>Публикация</th><th></th></tr></thead><tbody>"
                      + rows + "</tbody></table>")
                + "</div>";

        Web.sendHtml(exchange, 200, Html.page("Кабинет продавца", user, "seller", body));
    }

    private static String verificationBlock(Map<String, Object> user) {
        String status = Values.str(user, "seller_verification_status");
        if ("APPROVED".equals(status)) {
            return "<div class='flash ok'>Верификация пройдена. Компания: <b>"
                    + Html.esc(Values.str(user, "company")) + "</b>, ИНН: <b>"
                    + Html.esc(Values.str(user, "inn")) + "</b></div>";
        }
        if ("PENDING".equals(status)) {
            return "<div class='flash warn'>Заявка на проверке. Пока статус не подтверждён, "
                    + "карточки создавать нельзя.</div>";
        }
        return "<form method='post' action='/seller' class='stack'>"
                + "<input type='hidden' name='action' value='verify'>"
                + Html.field("Компания или ИП", "company", Values.str(user, "company"), "text")
                + Html.field("ИНН (10 или 12 цифр)", "inn", Values.str(user, "inn"), "text")
                + "<button class='btn primary'>Отправить заявку</button></form>";
    }

    public static void action(HttpExchange exchange) throws Exception {
        Map<String, Object> user = Auth.currentUser(exchange);
        Map<String, String> params = Web.params(exchange);
        String action = params.get("action");

        try {
            if ("verify".equals(action)) {
                SellerService.submitVerification(Values.num(user, "id"),
                        params.get("company"), params.get("inn"));
                Web.redirect(exchange, "/seller", "Заявка отправлена администратору", null);
                return;
            }
            if ("create-agent".equals(action)) {
                SellerService.createAgent(user, params.get("title"), params.get("description"),
                        params.get("category"), params.get("priceModel"), params.get("price"));
                Web.redirect(exchange, "/seller",
                        "Карточка создана и отправлена на модерацию", null);
                return;
            }
            if ("submit-agent".equals(action)) {
                SellerService.submitAgent(user, Web.intParam(params, "agentId", 0));
                Web.redirect(exchange, "/seller",
                        "Карточка отправлена на модерацию повторно", null);
                return;
            }
            Web.redirect(exchange, "/seller");
        } catch (AppException e) {
            Web.redirect(exchange, "/seller", null, e.getMessage());
        }
    }
}
