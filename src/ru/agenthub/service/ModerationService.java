package ru.agenthub.service;

import java.sql.SQLException;
import java.util.List;
import ru.agenthub.dao.AgentDao;
import ru.agenthub.dao.UserDao;
import ru.agenthub.db.Db;
import ru.agenthub.entity.Agent;
import ru.agenthub.entity.Enums;
import ru.agenthub.entity.User;
import ru.agenthub.util.AppException;
import ru.agenthub.util.Validators;

/**
 * БП-3. Модерация карточки ИИ-агента.
 *
 * Продавец создаёт карточку, она попадает на проверку (PENDING),
 * администратор одобряет (APPROVED + публикация) или отклоняет (REJECTED
 * с комментарием). Публикуются только проверенные карточки.
 */
public class ModerationService {

    private final AgentDao agents = new AgentDao();
    private final UserDao users = new UserDao();

    /**
     * Создание карточки. Продавец обязан быть верифицированным,
     * карточка сразу уходит на модерацию.
     */
    public int create(User seller, String title, String description, String category,
                      String priceModel, String price) throws AppException, SQLException {
        if (seller == null || !seller.isSeller()) {
            throw new AppException("Карточки создают только продавцы");
        }
        String titleValue = Validators.text(title, "Название", 200);
        String descriptionValue = Validators.text(description, "Описание", 4000);
        String categoryValue = Validators.text(category, "Категория", 100);
        Enums.PriceModel model = Enums.parse(Enums.PriceModel.class, priceModel,
                Enums.PriceModel.ONE_TIME);
        java.math.BigDecimal priceValue = Validators.price(price);

        return Db.tx(connection -> {
            User fresh = users.findById(connection, seller.getId());
            if (fresh == null || !fresh.isVerifiedSeller()) {
                throw new AppException(
                        "Сначала пройдите верификацию продавца — без неё карточки не публикуются");
            }

            Agent agent = new Agent();
            agent.setSellerId(fresh.getId());
            agent.setTitle(titleValue);
            agent.setDescription(descriptionValue);
            agent.setCategory(categoryValue);
            agent.setPriceModel(model);
            agent.setPrice(priceValue);
            agent.setModerationStatus(Enums.ModerationStatus.PENDING);
            agent.setPublished(false);

            int id = agents.insert(connection, agent);
            Audit.write(connection, fresh.getId(), "AGENT_CREATED", "ai_agents", id,
                    "Карточка «" + titleValue + "» отправлена на модерацию");
            return id;
        });
    }

    /** Повторная отправка отклонённой карточки на модерацию. */
    public void submit(int agentId, User seller) throws AppException, SQLException {
        if (seller == null) {
            throw new AppException("Требуется вход в систему");
        }
        Db.tx(connection -> {
            Agent agent = agents.findById(connection, agentId);
            if (agent == null) {
                throw new AppException("Карточка не найдена");
            }
            if (agent.getSellerId() != seller.getId() && !seller.isAdmin()) {
                throw new AppException("Это карточка другого продавца");
            }
            if (agent.getModerationStatus() == Enums.ModerationStatus.PENDING) {
                throw new AppException("Карточка уже на модерации");
            }
            if (agent.getModerationStatus() == Enums.ModerationStatus.APPROVED) {
                throw new AppException("Карточка уже одобрена");
            }

            agents.updateStatus(connection, agentId, Enums.ModerationStatus.PENDING,
                    null, false);
            Audit.write(connection, seller.getId(), "AGENT_SUBMITTED", "ai_agents", agentId,
                    "Карточка отправлена на модерацию повторно");
            return null;
        });
    }

    /** Одобрение: карточка становится видимой в каталоге. */
    public void approve(int agentId, User admin) throws AppException, SQLException {
        decision(agentId, admin, true, null);
    }

    /** Отклонение с обязательным комментарием для продавца. */
    public void reject(int agentId, User admin, String comment) throws AppException, SQLException {
        String reason = Validators.text(comment, "Комментарий модератора", 500);
        decision(agentId, admin, false, reason);
    }

    private void decision(int agentId, User admin, boolean approve, String comment)
            throws AppException, SQLException {
        if (admin == null || !admin.isAdmin()) {
            throw new AppException("Действие доступно только администратору");
        }
        Db.tx(connection -> {
            Agent agent = agents.findById(connection, agentId);
            if (agent == null) {
                throw new AppException("Карточка не найдена");
            }
            if (agent.getModerationStatus() != Enums.ModerationStatus.PENDING) {
                throw new AppException("Карточка не находится на модерации");
            }

            agents.updateModeration(connection, agentId,
                    approve ? Enums.ModerationStatus.APPROVED : Enums.ModerationStatus.REJECTED,
                    comment, admin.getId(), approve);

            Audit.write(connection, admin.getId(),
                    approve ? "AGENT_APPROVED" : "AGENT_REJECTED",
                    "ai_agents", agentId,
                    approve ? "Карточка «" + agent.getTitle() + "» опубликована"
                            : "Карточка отклонена: " + comment);
            return null;
        });
    }

    /** Очередь модерации карточек. */
    public List<Agent> pending() throws SQLException, AppException {
        return Db.read(connection -> agents.findByModerationStatus(
                connection, Enums.ModerationStatus.PENDING));
    }

    /** Карточки продавца для кабинета. */
    public List<Agent> bySeller(int sellerId) throws SQLException, AppException {
        return Db.read(connection -> agents.findBySeller(connection, sellerId));
    }
}
