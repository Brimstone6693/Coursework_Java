package agenthub.service;

import agenthub.Config;
import agenthub.db.Db;
import agenthub.db.Values;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * БП-4. Каталог: поиск, фильтры, сортировка и пагинация.
 *
 * В выборку попадают только одобренные и опубликованные карточки продавцов,
 * которые не заблокированы. Значения из формы подставляются параметрами,
 * сортировка выбирается из белого списка — SQL-инъекция невозможна.
 */
public final class CatalogService {

    /** Страница результатов вместе с общим количеством. */
    public static final class Page {
        public final List<Map<String, Object>> items;
        public final int total;
        public final int pages;
        public final int number;

        Page(List<Map<String, Object>> items, int total, int pages, int number) {
            this.items = items;
            this.total = total;
            this.pages = pages;
            this.number = number;
        }
    }

    private CatalogService() {
    }

    public static Page search(String text, String category, String sort, int pageNumber)
            throws Exception {
        StringBuilder where = new StringBuilder(
                " WHERE a.moderation_status = 'APPROVED' AND a.is_published = 1"
                + " AND u.is_blocked = 0");
        List<Object> filter = new ArrayList<Object>();

        String query = text == null ? "" : text.trim();
        if (!query.isEmpty()) {
            where.append(" AND (a.title LIKE ? OR a.description LIKE ?)");
            filter.add("%" + query + "%");
            filter.add("%" + query + "%");
        }
        String group = category == null ? "" : category.trim();
        if (!group.isEmpty()) {
            where.append(" AND a.category = ?");
            filter.add(group);
        }

        String base = " FROM ai_agents a JOIN users u ON u.id = a.seller_id" + where;
        int total = Values.num(Db.row("SELECT COUNT(*) AS c" + base, filter.toArray()), "c");
        int pages = Math.max(1, (total + Config.PAGE_SIZE - 1) / Config.PAGE_SIZE);
        int number = Math.max(1, Math.min(pageNumber, pages));

        List<Object> params = new ArrayList<Object>(filter);
        params.add(Integer.valueOf(Config.PAGE_SIZE));
        params.add(Integer.valueOf((number - 1) * Config.PAGE_SIZE));

        List<Map<String, Object>> items = Db.rows(
                "SELECT a.*, u.full_name AS seller_name,"
                + " (SELECT COUNT(*) FROM reviews r WHERE r.agent_id = a.id"
                + "   AND r.status = 'PUBLISHED') AS reviews_count"
                + base + " ORDER BY " + orderBy(sort) + " LIMIT ? OFFSET ?",
                params.toArray());
        return new Page(items, total, pages, number);
    }

    private static String orderBy(String sort) {
        if ("price_asc".equals(sort)) {
            return "a.price ASC, a.id ASC";
        }
        if ("price_desc".equals(sort)) {
            return "a.price DESC, a.id ASC";
        }
        if ("new".equals(sort)) {
            return "a.created_at DESC, a.id DESC";
        }
        return "a.rating_avg DESC, a.id ASC";
    }

    /** Категории, по которым есть опубликованные агенты. */
    public static List<String> categories() throws Exception {
        List<Map<String, Object>> rows = Db.rows(
                "SELECT DISTINCT category FROM ai_agents WHERE moderation_status = 'APPROVED'"
                + " AND is_published = 1 ORDER BY category");
        List<String> result = new ArrayList<String>();
        for (Map<String, Object> row : rows) {
            result.add(Values.str(row, "category"));
        }
        return result;
    }

    public static Map<String, Object> findAgent(int agentId) throws Exception {
        return Db.row("SELECT a.*, u.full_name AS seller_name FROM ai_agents a"
                + " JOIN users u ON u.id = a.seller_id WHERE a.id = ?", agentId);
    }

    /** Карточка доступна для покупки и тестирования? */
    public static boolean isPublished(Map<String, Object> agent) {
        return agent != null
                && "APPROVED".equals(Values.str(agent, "moderation_status"))
                && Values.flag(agent, "is_published");
    }
}
