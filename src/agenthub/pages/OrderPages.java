package agenthub.pages;

import agenthub.db.Values;
import agenthub.service.CatalogService;
import agenthub.service.OrderService;
import agenthub.service.ReviewService;
import agenthub.util.AppException;
import agenthub.web.Auth;
import agenthub.web.Html;
import agenthub.web.Web;
import com.sun.net.httpserver.HttpExchange;

import java.util.List;
import java.util.Map;

/** БП-6 и БП-7 со стороны покупателя: оформление, оплата, заказы и отзывы. */
public final class OrderPages {

    private OrderPages() {
    }

    public static void checkout(HttpExchange exchange) throws Exception {
        Map<String, Object> user = Auth.currentUser(exchange);
        int agentId = Web.intParam(Web.params(exchange), "agentId", 0);

        Map<String, Object> agent = CatalogService.findAgent(agentId);
        if (!CatalogService.isPublished(agent)) {
            Web.redirect(exchange, "/catalog", null, "Агент недоступен для покупки");
            return;
        }

        Map<String, Object> order;
        try {
            order = OrderService.createOrGet(Values.num(user, "id"), agentId);
        } catch (AppException e) {
            Web.redirect(exchange, "/catalog", null, e.getMessage());
            return;
        }

        String body = "<div class='crumbs'><a href='/catalog'>Каталог</a> / "
                + Html.esc(Values.str(agent, "title")) + " / Оформление</div>"
                + "<div class='steps'><span class='step done'>1 · Заказ создан</span>"
                + "<span class='step on'>2 · Оплата</span><span class='step'>3 · Доступ</span>"
                + "</div><div class='checkout'><form class='card' method='post' action='/checkout'>"
                + "<input type='hidden' name='orderId' value='" + Values.num(order, "id") + "'>"
                + "<div class='panel-head'><h3>Способ оплаты</h3></div><div class='panel stack'>"
                + payOption("card", "Банковская карта", "Visa, Mastercard, МИР", true)
                + payOption("sbp", "СБП", "По QR-коду", false)
                + payOption("invoice", "Счёт для юрлица", "Доступ после поступления средств", false)
                + "<div class='flash info'>Демо-режим: реальное списание не производится.</div>"
                + "<button class='btn primary' type='submit'>Оплатить "
                + Html.money(Values.dec(order, "amount")) + "</button></div></form>"
                + "<aside class='card panel'><div class='sect'>Итого</div>"
                + "<div class='sum'><span>Заказ</span><b>№ " + Values.num(order, "id")
                + "</b></div><div class='sum'><span>Агент</span><b>"
                + Html.esc(Values.str(agent, "title")) + "</b></div>"
                + "<div class='sum total'><span>К оплате</span><b>"
                + Html.money(Values.dec(order, "amount")) + "</b></div></aside></div>";

        Web.sendHtml(exchange, 200, Html.page("Оформление", user, "catalog", body));
    }

    private static String payOption(String value, String title, String hint, boolean checked) {
        return "<label class='pay'><input type='radio' name='method' value='" + value + "'"
                + (checked ? " checked" : "") + "><span><b>" + title
                + "</b><br><span class='hint'>" + hint + "</span></span></label>";
    }

    public static void pay(HttpExchange exchange) throws Exception {
        Map<String, Object> user = Auth.currentUser(exchange);
        Map<String, String> params = Web.params(exchange);
        int orderId = Web.intParam(params, "orderId", 0);
        try {
            OrderService.pay(orderId, Values.num(user, "id"), params.get("method"));
            Web.redirect(exchange, "/orders", "Оплата прошла, доступ к агенту выдан", null);
        } catch (AppException e) {
            Web.redirect(exchange, "/orders", null, e.getMessage());
        }
    }

    public static void orders(HttpExchange exchange) throws Exception {
        Map<String, Object> user = Auth.currentUser(exchange);
        List<Map<String, Object>> orders = OrderService.byBuyer(Values.num(user, "id"));

        StringBuilder rows = new StringBuilder();
        for (Map<String, Object> order : orders) {
            int orderId = Values.num(order, "id");
            String status = Values.str(order, "status");
            boolean canReview = "COMPLETED".equals(status) && Values.ref(order, "review_id") == null;

            StringBuilder actions = new StringBuilder();
            if (canReview) {
                actions.append("<form method='post' action='/orders' class='actions'>")
                        .append("<input type='hidden' name='action' value='review'>")
                        .append("<input type='hidden' name='orderId' value='").append(orderId)
                        .append("'><select class='field sm' name='rating'>")
                        .append("<option value='5'>5</option><option value='4'>4</option>")
                        .append("<option value='3'>3</option><option value='2'>2</option>")
                        .append("<option value='1'>1</option></select>")
                        .append("<input class='field sm' name='comment' placeholder='Комментарий'")
                        .append(" style='width:160px'>")
                        .append("<button class='btn sm primary'>Отзыв</button></form>");
            }
            if ("ACTIVE".equals(status)) {
                actions.append("<form method='post' action='/orders' class='actions'>")
                        .append("<input type='hidden' name='action' value='complete'>")
                        .append("<input type='hidden' name='orderId' value='").append(orderId)
                        .append("'><button class='btn sm outline'>Завершить</button></form>");
            }
            if ("AWAITING_PAYMENT".equals(status)) {
                actions.append("<a class='btn sm primary' href='/checkout?agentId=")
                        .append(Values.num(order, "agent_id")).append("'>Оплатить</a>");
            }
            if (Values.ref(order, "review_id") != null) {
                actions.append(Html.statusBadge(Values.str(order, "review_status")));
            }

            rows.append("<tr><td><b>№ ").append(orderId).append("</b><div class='hint'>")
                    .append(Html.fmtDate(Values.date(order, "created_at")))
                    .append("</div></td><td>").append(Html.esc(Values.str(order, "agent_title")))
                    .append("</td><td class='hint'>")
                    .append("SUBSCRIPTION".equals(Values.str(order, "order_type"))
                            ? "Подписка" : "Разовый")
                    .append("</td><td><b>").append(Html.money(Values.dec(order, "amount")))
                    .append("</b></td><td>").append(Html.statusBadge(status))
                    .append("</td><td>")
                    .append(actions.length() == 0 ? "<span class='hint'>—</span>" : actions)
                    .append("</td></tr>");
        }

        String body = "<div class='page-head'><div><h1>Мои заказы</h1>"
                + "<p class='sub'>Отзыв доступен после завершения заказа.</p></div></div>"
                + "<div class='card'><div class='panel-head'><h3>Заказы</h3>"
                + "<span class='hint'>orders</span></div>"
                + (orders.isEmpty()
                    ? "<div class='empty'>Заказов пока нет. <a href='/catalog'>В каталог</a></div>"
                    : "<table class='tbl'><thead><tr><th>Заказ</th><th>Агент</th><th>Тип</th>"
                      + "<th>Сумма</th><th>Статус</th><th>Действие</th></tr></thead><tbody>"
                      + rows + "</tbody></table>")
                + "</div>";

        Web.sendHtml(exchange, 200, Html.page("Мои заказы", user, "orders", body));
    }

    public static void action(HttpExchange exchange) throws Exception {
        Map<String, Object> user = Auth.currentUser(exchange);
        Map<String, String> params = Web.params(exchange);
        int buyerId = Values.num(user, "id");
        int orderId = Web.intParam(params, "orderId", 0);
        String action = params.get("action");

        try {
            if ("complete".equals(action)) {
                OrderService.complete(orderId, buyerId);
                Web.redirect(exchange, "/orders", "Заказ завершён, можно оставить отзыв", null);
                return;
            }
            if ("review".equals(action)) {
                ReviewService.add(buyerId, orderId, Web.intParam(params, "rating", 5),
                        params.get("comment"));
                Web.redirect(exchange, "/orders", "Отзыв отправлен на модерацию", null);
                return;
            }
            Web.redirect(exchange, "/orders");
        } catch (AppException e) {
            Web.redirect(exchange, "/orders", null, e.getMessage());
        }
    }
}
