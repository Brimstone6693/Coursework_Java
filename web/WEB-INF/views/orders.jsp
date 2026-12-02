<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageSection" value="orders"/>
<c:set var="pageTitle" value="Мои заказы"/>
<%@ include file="header.jspf" %>

<div class="wrap page">
    <div class="page-head">
        <div>
            <h1>Мои заказы</h1>
            <p class="sub">
                Доступы к агентам, статусы оплаты и отзывы. Отзыв можно оставить
                только по завершённому заказу.
            </p>
        </div>
    </div>

    <div class="kpi-row">
        <div class="kpi card"><div class="label">Всего заказов</div>
            <div class="value">${total}</div></div>
        <div class="kpi card"><div class="label">Активных доступов</div>
            <div class="value">${activeCount}</div></div>
        <div class="kpi card"><div class="label">Ожидают оплаты</div>
            <div class="value">${awaitingCount}</div></div>
        <div class="kpi card"><div class="label">Потрачено</div>
            <div class="value" style="font-size:20px">${spentLabel}</div></div>
    </div>

    <div class="card">
        <div class="panel-head">
            <h3>Заказы</h3>
            <span class="hint">таблица orders</span>
        </div>

        <c:choose>
            <c:when test="${empty orders}">
                <div class="empty">
                    <div class="ico">&#128230;</div>
                    Заказов пока нет. <a href="${ctx}/catalog">Выберите агента в каталоге</a>.
                </div>
            </c:when>
            <c:otherwise>
                <table class="table">
                    <thead>
                    <tr>
                        <th>Заказ</th>
                        <th>Агент</th>
                        <th>Тип</th>
                        <th>Сумма</th>
                        <th>Статус</th>
                        <th style="text-align:right">Действие</th>
                    </tr>
                    </thead>
                    <tbody>
                    <c:forEach var="o" items="${orders}">
                        <tr>
                            <td>
                                <div class="strong">№ ${o.id}</div>
                                <div class="muted">${o.createdAtText}</div>
                            </td>
                            <td>
                                <a class="strong" href="${ctx}/agent?id=${o.agentId}">
                                    <c:out value="${o.agentTitle}"/></a>
                                <c:if test="${not empty o.expiresAtText}">
                                    <div class="muted">до ${o.expiresAtText}</div>
                                </c:if>
                            </td>
                            <td class="muted"><c:out value="${o.typeLabel}"/></td>
                            <td class="strong">${o.amountLabel}</td>
                            <td><span class="${o.statusBadge}">${o.statusLabel}</span></td>
                            <td>
                                <div class="actions">
                                    <c:if test="${o.canReview}">
                                        <details>
                                            <summary>Оставить отзыв</summary>
                                            <form method="post" action="${ctx}/orders"
                                                  class="form-grid" style="margin-top:10px;text-align:left">
                                                <input type="hidden" name="action" value="review">
                                                <input type="hidden" name="orderId" value="${o.id}">
                                                <div class="form-row">
                                                    <label>Оценка</label>
                                                    <select class="field" name="rating" required>
                                                        <option value="5">5 — отлично</option>
                                                        <option value="4">4 — хорошо</option>
                                                        <option value="3">3 — нормально</option>
                                                        <option value="2">2 — плохо</option>
                                                        <option value="1">1 — ужасно</option>
                                                    </select>
                                                </div>
                                                <div class="form-row">
                                                    <label>Комментарий</label>
                                                    <textarea class="field" name="comment"
                                                              maxlength="2000"
                                                              placeholder="Что понравилось, что улучшить"></textarea>
                                                </div>
                                                <button class="btn btn--primary btn--sm"
                                                        type="submit">Отправить на модерацию</button>
                                            </form>
                                        </details>
                                    </c:if>

                                    <c:if test="${o.reviewed}">
                                        <span class="badge badge--gray">Отзыв оставлен</span>
                                    </c:if>

                                    <c:if test="${o.active}">
                                        <form method="post" action="${ctx}/orders">
                                            <input type="hidden" name="action" value="complete">
                                            <input type="hidden" name="orderId" value="${o.id}">
                                            <button class="btn btn--outline btn--sm" type="submit">
                                                Завершить</button>
                                        </form>
                                    </c:if>

                                    <c:if test="${o.awaitingPayment}">
                                        <a class="btn btn--primary btn--sm"
                                           href="${ctx}/checkout?agentId=${o.agentId}">Оплатить</a>
                                        <form method="post" action="${ctx}/orders">
                                            <input type="hidden" name="action" value="cancel">
                                            <input type="hidden" name="orderId" value="${o.id}">
                                            <button class="btn btn--ghost btn--sm" type="submit">
                                                Отменить</button>
                                        </form>
                                    </c:if>
                                </div>
                            </td>
                        </tr>
                    </c:forEach>
                    </tbody>
                </table>
            </c:otherwise>
        </c:choose>
    </div>

    <div class="banner banner--info" style="margin-top:16px">
        <span>&#8505;</span>
        <div>
            Отзыв создаётся со статусом <b>PENDING</b> и попадает в очередь модерации.
            Рейтинг агента пересчитывается только после публикации.
        </div>
    </div>
</div>

<%@ include file="footer.jspf" %>
