<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageSection" value="admin"/>
<c:set var="pageTitle" value="Админ-панель"/>
<%@ include file="header.jspf" %>

<div class="wrap page">
    <div class="page-head">
        <div>
            <h1>Админ-панель</h1>
            <p class="sub">
                Верификация продавцов, модерация карточек и отзывов —
                три автоматизированных процесса в одном разделе.
            </p>
        </div>
    </div>

    <div class="tabs">
        <a href="${ctx}/admin?tab=verify" class="${tab eq 'verify' ? 'on' : ''}">
            Верификация продавцов<span class="count">${verifyCount}</span></a>
        <a href="${ctx}/admin?tab=agents" class="${tab eq 'agents' ? 'on' : ''}">
            Модерация карточек<span class="count">${agentsCount}</span></a>
        <a href="${ctx}/admin?tab=reviews" class="${tab eq 'reviews' ? 'on' : ''}">
            Модерация отзывов<span class="count">${reviewsCount}</span></a>
    </div>

    <c:if test="${tab eq 'verify'}">
        <div class="card">
            <div class="panel-head">
                <h3>Заявки на верификацию</h3>
                <span class="hint">users.seller_verification_status = PENDING</span>
            </div>
            <c:choose>
                <c:when test="${empty pendingSellers}">
                    <div class="empty"><div class="ico">&#10003;</div>Очередь пуста</div>
                </c:when>
                <c:otherwise>
                    <table class="table">
                        <thead>
                        <tr><th>Продавец</th><th>Компания / ИНН</th><th>Дата заявки</th>
                            <th style="text-align:right">Решение</th></tr>
                        </thead>
                        <tbody>
                        <c:forEach var="s" items="${pendingSellers}">
                            <tr>
                                <td>
                                    <div class="strong"><c:out value="${s.fullName}"/></div>
                                    <div class="muted"><c:out value="${s.email}"/></div>
                                </td>
                                <td class="muted">
                                    <c:out value="${s.company}"/><br>ИНН <c:out value="${s.inn}"/>
                                </td>
                                <td class="muted">${s.createdAtText}</td>
                                <td>
                                    <div class="actions">
                                        <form method="post" action="${ctx}/admin"
                                              style="display:flex;gap:6px;align-items:center">
                                            <input type="hidden" name="action" value="verify-reject">
                                            <input type="hidden" name="sellerId" value="${s.id}">
                                            <input class="field" name="comment" required
                                                   placeholder="Причина отказа"
                                                   style="width:170px;padding:6px 9px;font-size:12.5px">
                                            <button class="btn btn--sm btn--danger" type="submit">
                                                Отклонить</button>
                                        </form>
                                        <form method="post" action="${ctx}/admin">
                                            <input type="hidden" name="action" value="verify-approve">
                                            <input type="hidden" name="sellerId" value="${s.id}">
                                            <button class="btn btn--sm btn--green" type="submit">
                                                Одобрить</button>
                                        </form>
                                    </div>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </c:otherwise>
            </c:choose>
        </div>
    </c:if>

    <c:if test="${tab eq 'agents'}">
        <div class="card">
            <div class="panel-head">
                <h3>Карточки на модерации</h3>
                <span class="hint">ai_agents.moderation_status = PENDING</span>
            </div>
            <c:choose>
                <c:when test="${empty pendingAgents}">
                    <div class="empty"><div class="ico">&#10003;</div>Очередь пуста</div>
                </c:when>
                <c:otherwise>
                    <table class="table">
                        <thead>
                        <tr><th>Карточка</th><th>Продавец</th><th>Цена</th>
                            <th style="text-align:right">Решение</th></tr>
                        </thead>
                        <tbody>
                        <c:forEach var="a" items="${pendingAgents}">
                            <tr>
                                <td>
                                    <div class="strong"><c:out value="${a.title}"/></div>
                                    <div class="muted"><c:out value="${a.category}"/> ·
                                        <c:out value="${a.priceModelLabel}"/></div>
                                    <div class="muted" style="max-width:420px">
                                        <c:out value="${a.description}"/>
                                    </div>
                                </td>
                                <td class="muted"><c:out value="${a.sellerName}"/></td>
                                <td class="muted">${a.priceLabel}</td>
                                <td>
                                    <div class="actions">
                                        <form method="post" action="${ctx}/admin"
                                              style="display:flex;gap:6px;align-items:center">
                                            <input type="hidden" name="action" value="agent-reject">
                                            <input type="hidden" name="agentId" value="${a.id}">
                                            <input class="field" name="comment" required
                                                   placeholder="Комментарий продавцу"
                                                   style="width:180px;padding:6px 9px;font-size:12.5px">
                                            <button class="btn btn--sm btn--danger" type="submit">
                                                Отклонить</button>
                                        </form>
                                        <form method="post" action="${ctx}/admin">
                                            <input type="hidden" name="action" value="agent-approve">
                                            <input type="hidden" name="agentId" value="${a.id}">
                                            <button class="btn btn--sm btn--green" type="submit">
                                                Опубликовать</button>
                                        </form>
                                    </div>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </c:otherwise>
            </c:choose>
        </div>
    </c:if>

    <c:if test="${tab eq 'reviews'}">
        <div class="card">
            <div class="panel-head">
                <h3>Отзывы на модерации</h3>
                <span class="hint">reviews.status = PENDING</span>
            </div>
            <c:choose>
                <c:when test="${empty pendingReviews}">
                    <div class="empty"><div class="ico">&#10003;</div>Очередь пуста</div>
                </c:when>
                <c:otherwise>
                    <table class="table">
                        <thead>
                        <tr><th>Отзыв</th><th>Агент</th><th>Оценка</th>
                            <th style="text-align:right">Решение</th></tr>
                        </thead>
                        <tbody>
                        <c:forEach var="r" items="${pendingReviews}">
                            <tr>
                                <td>
                                    <div class="strong"><c:out value="${r.buyerName}"/></div>
                                    <div class="muted">заказ № ${r.orderId}</div>
                                    <div class="muted" style="max-width:420px">
                                        <c:out value="${r.comment}"/>
                                    </div>
                                </td>
                                <td class="muted"><c:out value="${r.agentTitle}"/></td>
                                <td><span class="stars">${r.stars}</span></td>
                                <td>
                                    <div class="actions">
                                        <form method="post" action="${ctx}/admin">
                                            <input type="hidden" name="action" value="review-reject">
                                            <input type="hidden" name="reviewId" value="${r.id}">
                                            <button class="btn btn--sm btn--danger" type="submit">
                                                Отклонить</button>
                                        </form>
                                        <form method="post" action="${ctx}/admin">
                                            <input type="hidden" name="action" value="review-approve">
                                            <input type="hidden" name="reviewId" value="${r.id}">
                                            <button class="btn btn--sm btn--green" type="submit">
                                                Опубликовать</button>
                                        </form>
                                    </div>
                                </td>
                            </tr>
                        </c:forEach>
                        </tbody>
                    </table>
                </c:otherwise>
            </c:choose>
        </div>
    </c:if>

    <div class="card" style="margin-top:18px">
        <div class="panel-head">
            <h3>Журнал действий</h3>
            <span class="hint">таблица audit_log — прослеживаемость процессов</span>
        </div>
        <div class="panel">
            <c:choose>
                <c:when test="${empty audit}">
                    <div class="empty">Записей пока нет</div>
                </c:when>
                <c:otherwise>
                    <c:forEach var="l" items="${audit}">
                        <div class="audit-row">
                            <span class="act"><c:out value="${l.action}"/></span>
                            <span class="det">
                                <c:out value="${l.actorName}"/> ·
                                <c:out value="${l.details}"/> ·
                                ${l.createdAtText}
                            </span>
                        </div>
                    </c:forEach>
                </c:otherwise>
            </c:choose>
        </div>
    </div>
</div>

<%@ include file="footer.jspf" %>
