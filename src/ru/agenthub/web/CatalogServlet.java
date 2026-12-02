package ru.agenthub.web;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import ru.agenthub.dao.CatalogQuery;
import ru.agenthub.entity.Agent;
import ru.agenthub.entity.Enums;
import ru.agenthub.service.CatalogService;
import ru.agenthub.util.AppException;

/**
 * БП-4. Каталог: поиск, фильтры, сортировка, пагинация.
 * В выборку попадают только одобренные и опубликованные карточки.
 */
@WebServlet("/catalog")
public class CatalogServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final CatalogService catalog = new CatalogService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        CatalogQuery query = new CatalogQuery()
                .setText(Web.param(request, "q"))
                .setCategory(Web.param(request, "category"))
                .setSort(Web.param(request, "sort"))
                .setPage(Web.intParam(request, "page", 1))
                .setPageSize(6)
                .setMinPrice(parsePrice(Web.param(request, "min")))
                .setMaxPrice(parsePrice(Web.param(request, "max")));

        String model = Web.param(request, "model");
        if (!model.isEmpty() && !"any".equals(model)) {
            query.setPriceModel(Enums.parse(Enums.PriceModel.class, model, null));
        }

        try {
            List<Agent> agents = catalog.search(query);
            int total = catalog.count(query);
            int pages = catalog.pages(query);

            request.setAttribute("agents", agents);
            request.setAttribute("total", Integer.valueOf(total));
            request.setAttribute("pages", Integer.valueOf(pages));
            request.setAttribute("page", Integer.valueOf(query.getPage()));
            request.setAttribute("categories", catalog.categories());
            request.setAttribute("q", query.getText());
            request.setAttribute("category", query.getCategory());
            request.setAttribute("sort", query.getSort());
            request.setAttribute("model", model);
            request.setAttribute("min", Web.param(request, "min"));
            request.setAttribute("max", Web.param(request, "max"));
            Web.view(request, response, "catalog.jsp");
        } catch (SQLException e) {
            throw new ServletException("Ошибка выборки каталога", e);
        } catch (AppException e) {
            throw new ServletException("Ошибка данных каталога", e);
        }
    }

    /** Цена в фильтре может быть пустой или некорректной — тогда фильтр не применяется. */
    private BigDecimal parsePrice(String raw) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(raw.replace(',', '.'));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
