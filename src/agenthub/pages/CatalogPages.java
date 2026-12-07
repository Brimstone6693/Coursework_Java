package agenthub.pages;

import agenthub.db.Db;
import agenthub.db.Values;
import agenthub.service.CatalogService;
import agenthub.service.CatalogService.Page;
import agenthub.service.ReviewService;
import agenthub.web.Auth;
import agenthub.web.Html;
import agenthub.web.Web;
import com.sun.net.httpserver.HttpExchange;

import java.util.List;
import java.util.Map;

/** БП-4. Каталог и карточка агента. */
public final class CatalogPages {

    private CatalogPages() {
    }

    public static void catalog(HttpExchange exchange) throws Exception {
        Map<String, String> params = Web.params(exchange);
        String text = Web.trim(params.get("q"));
        String category = Web.trim(params.get("category"));
        String sort = Web.trim(params.get("sort"));
        Page page = CatalogService.search(text, category, sort,
                Web.intParam(params, "page", 1));
        List<String> categories = CatalogService.categories();

        StringBuilder cards = new StringBuilder();
        for (Map<String, Object> agent : page.items) {
            cards.append("<a class='card agent' href='/agent?id=")
                    .append(Values.num(agent, "id")).append("'>")
                    .append("<div class='thumb' style='background:")
                    .append(Html.gradient(agent)).append("'>")
                    .append("<span class='glyph'>").append(Html.glyph(agent)).append("</span>")
                    .append(Html.esc(Values.str(agent, "category"))).append("</div>")
                    .append("<div class='agent-body'><h3>")
                    .append(Html.esc(Values.str(agent, "title"))).append("</h3>")
                    .append("<p class='desc'>")
                    .append(Html.esc(Values.str(agent, "description"))).append("</p>")
                    .append("<div class='meta'><span class='price'>")
                    .append(Html.money(Values.dec(agent, "price"))).append(" <small>")
                    .append(Html.priceUnit(Values.str(agent, "price_model"))).append("</small></span>")
                    .append("<span class='rating'>&#9733; ")
                    .append(Html.ratingText(Values.dec(agent, "rating_avg")))
                    .append(" (").append(Values.num(agent, "reviews_count")).append(")</span>")
                    .append("</div></div></a>");
        }

        StringBuilder options = new StringBuilder("<option value=''>Все категории</option>");
        for (String name : categories) {
            options.append("<option value='").append(Html.esc(name)).append("'")
                    .append(name.equals(category) ? " selected" : "").append(">")
                    .append(Html.esc(name)).append("</option>");
        }

        String body = "<div class='page-head'><div><h1>Каталог ИИ-агентов</h1>"
                + "<p class='sub'>Опубликованные карточки проверенных продавцов.</p></div>"
                + "<div class='hint'>Найдено: <b>" + page.total + "</b></div></div>"
                + "<div class='catalog'><form class='card filters' method='get' action='/catalog'>"
                + "<div class='group'><label class='lbl'>Поиск</label>"
                + "<input class='field' name='q' value='" + Html.esc(text)
                + "' placeholder='Название или описание'></div>"
                + "<div class='group'><label class='lbl'>Категория</label>"
                + "<select class='field' name='category'>" + options + "</select></div>"
                + "<div class='group'><label class='lbl'>Сортировка</label>"
                + "<select class='field' name='sort'>"
                + option("rating", "По рейтингу", sort)
                + option("price_asc", "Сначала дешёвые", sort)
                + option("price_desc", "Сначала дорогие", sort)
                + option("new", "Сначала новые", sort)
                + "</select></div>"
                + "<div class='group'><button class='btn primary block' type='submit'>"
                + "Применить</button><a class='btn ghost block' href='/catalog'>Сбросить</a>"
                + "</div></form><div><div class='grid'>"
                + (cards.length() == 0
                        ? "<div class='card empty'>Ничего не нашлось. Измените фильтры.</div>"
                        : cards.toString())
                + "</div>" + pager(page, text, category, sort) + "</div></div>";

        Web.sendHtml(exchange, 200, Html.page("Каталог", Auth.currentUser(exchange), "catalog",
                body));
    }

    private static String option(String value, String label, String selected) {
        return "<option value='" + value + "'" + (value.equals(selected) ? " selected" : "")
                + ">" + label + "</option>";
    }

    private static String pager(Page page, String text, String category, String sort) {
        if (page.pages <= 1) {
            return "";
        }
        StringBuilder html = new StringBuilder("<div class='pager'>");
        for (int i = 1; i <= page.pages; i++) {
            String link = "/catalog?page=" + i + "&q=" + Web.enc(text)
                    + "&category=" + Web.enc(category) + "&sort=" + Web.enc(sort);
            html.append(i == page.number
                    ? "<span class='on'>" + i + "</span>"
                    : "<a href='" + link + "'>" + i + "</a>");
        }
        return html.append("</div>").toString();
    }

    public static void agent(HttpExchange exchange) throws Exception {
        Map<String, String> params = Web.params(exchange);
        Map<String, Object> agent = CatalogService.findAgent(Web.intParam(params, "id", 0));
        Map<String, Object> user = Auth.currentUser(exchange);

        if (agent == null) {
            notFound(exchange);
            return;
        }
        boolean published = CatalogService.isPublished(agent);
        boolean owner = user != null && (Auth.isAdmin(user)
                || (Auth.isSeller(user)
                    && Values.num(agent, "seller_id") == Values.num(user, "id")));
        if (!published && !owner) {
            Web.sendHtml(exchange, 404, Html.page("Не найдено", user, "catalog",
                    "<div class='card empty'><h2>Карточка не опубликована</h2>"
                    + "<p class='hint'>Она ещё не прошла модерацию.</p>"
                    + "<p class='hint'><a href='/catalog'>В каталог</a></p></div>"));
            return;
        }

        List<Map<String, Object>> reviews = ReviewService.publishedForAgent(
                Values.num(agent, "id"));
        StringBuilder reviewList = new StringBuilder();
        for (Map<String, Object> review : reviews) {
            reviewList.append("<div class='review'><div class='ava'>")
                    .append(Html.esc(Web.firstLetter(Values.str(review, "buyer_name"))))
                    .append("</div><div><b>")
                    .append(Html.esc(Values.str(review, "buyer_name"))).append("</b> ")
                    .append("<span class='hint'>")
                    .append(Html.fmtDate(Values.date(review, "created_at"))).append("</span>")
                    .append("<div class='stars'>")
                    .append(Html.stars(Values.num(review, "rating"))).append("</div>")
                    .append("<p>").append(Html.esc(Values.str(review, "comment")))
                    .append("</p></div></div>");
        }

        String moderationNote = "";
        if (!published) {
            moderationNote = "<div class='flash warn'>Карточка не опубликована: "
                    + Html.esc(Html.moderationLabel(Values.str(agent, "moderation_status")))
                    + (Values.str(agent, "moderation_comment").isEmpty() ? ""
                        : ". Комментарий модератора: "
                          + Html.esc(Values.str(agent, "moderation_comment")))
                    + "</div>";
        }

        String buyBox = published
                ? "<a class='btn primary block' href='/checkout?agentId="
                  + Values.num(agent, "id") + "'>Купить доступ</a>"
                  + "<a class='btn outline block' href='/sandbox?agentId="
                  + Values.num(agent, "id") + "'>Попробовать в песочнице</a>"
                : "<div class='flash warn'>Покупка недоступна</div>";

        String body = "<div class='crumbs'><a href='/catalog'>Каталог</a> / "
                + Html.esc(Values.str(agent, "category")) + "</div>"
                + "<div class='detail'><div class='stack'>"
                + "<div class='hero' style='background:" + Html.gradient(agent) + "'>"
                + "<div class='cat'>" + Html.esc(Values.str(agent, "category")) + "</div>"
                + "<h1>" + Html.esc(Values.str(agent, "title")) + "</h1>"
                + "<p>" + Html.esc(Values.str(agent, "description")) + "</p>"
                + "<div class='hero-stats'><div><b>"
                + Html.ratingText(Values.dec(agent, "rating_avg"))
                + "</b>рейтинг</div><div><b>" + reviews.size() + "</b>отзывов</div>"
                + "<div><b>" + Html.esc(Values.str(agent, "seller_name"))
                + "</b>продавец</div></div></div>" + moderationNote
                + "<div class='card'><div class='panel-head'><h3>Отзывы</h3></div>"
                + "<div class='panel'>" + (reviews.isEmpty()
                        ? "<p class='hint'>Пока нет опубликованных отзывов.</p>"
                        : reviewList.toString()) + "</div></div></div>"
                + "<aside class='card panel buy'><div class='amount'>"
                + Html.money(Values.dec(agent, "price")) + " <small>"
                + Html.priceUnit(Values.str(agent, "price_model")) + "</small></div>"
                + "<div class='hr'></div>" + buyBox + "<div class='hr'></div>"
                + "<p class='hint'>Тест бесплатно: " + agenthub.Config.SANDBOX_MINUTES
                + " минут и " + agenthub.Config.SANDBOX_REQUESTS + " запросов.</p>"
                + "</aside></div>";

        Web.sendHtml(exchange, 200, Html.page(Values.str(agent, "title"), user, "catalog", body));
    }

    public static void notFound(HttpExchange exchange) throws Exception {
        Web.sendHtml(exchange, 404, Html.page("Не найдено", null, "",
                "<div class='card empty'><h2>Страница не найдена</h2>"
                + "<p class='hint'><a href='/catalog'>Перейти в каталог</a></p></div>"));
    }
}
