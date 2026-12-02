package ru.agenthub.service;

import java.sql.SQLException;
import java.util.List;
import ru.agenthub.dao.AgentDao;
import ru.agenthub.dao.CatalogQuery;
import ru.agenthub.db.Db;
import ru.agenthub.entity.Agent;
import ru.agenthub.util.AppException;

/**
 * БП-4. Поиск и фильтрация агентов в каталоге.
 *
 * В каталог попадают только одобренные и опубликованные карточки
 * верифицированных продавцов. Поддерживаются поиск по тексту, фильтры
 * по категории, модели оплаты и цене, сортировка и пагинация.
 */
public class CatalogService {

    private final AgentDao agents = new AgentDao();

    public List<Agent> search(CatalogQuery query) throws SQLException, AppException {
        return Db.read(connection -> agents.search(connection, query));
    }

    public int count(CatalogQuery query) throws SQLException, AppException {
        return Db.read(connection -> agents.count(connection, query));
    }

    /** Число страниц для пагинатора. */
    public int pages(CatalogQuery query) throws SQLException, AppException {
        int total = count(query);
        return Math.max(1, (total + query.getPageSize() - 1) / query.getPageSize());
    }

    public Agent find(int id) throws SQLException, AppException {
        return Db.read(connection -> agents.findById(connection, id));
    }

    /** Категории, по которым есть опубликованные агенты. */
    public List<String> categories() throws SQLException, AppException {
        return Db.read(agents::categories);
    }
}
