<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageSection" value="seller"/>
<c:set var="pageTitle" value="Кабинет продавца"/>
<%@ include file="header.jspf" %>

<div class="wrap page">
    <div class="page-head">
        <div>
            <h1>Кабинет продавца</h1>
            <p class="sub">Верификация, карточки агентов и их статусы модерации.</p>
        </div>
    </div>

    <div class="kpi-row">
        <div class="kpi card"><div class="label">Карточек всего</div>
            <div class="value">${agents.size()}</div></div>
        <div class="kpi card"><div class="label">Опубликовано</div>
            <div class="value">${publishedCount}</div></div>
        <div class="kpi card"><div class="label">На модерации</div>
            <div class="value">${pendingCount}</div></div>
        <div class="kpi card"><div class="label">Выручка</div>
            <div class="value" style="font-size:20px">${revenueLabel}</div></div>
    </div>

    <div class="split-2">
        <div class="card panel">
            <div class="section-title">Верификация продавца</div>
            <div class="row" style="margin-bottom:10px">
                <span class="${seller.verificationBadge}">${seller.verificationLabel}</span>
            </div>

            <c:choose>
                <c:when test="${seller.sellerVerificationStatus eq 'APPROVED'}">
                    <p class="hint">
                        Верификация пройдена — карточки можно создавать и публиковать.
                        Компания: <b><c:out value="${seller.company}"/></b>,
                        ИНН: <b><c:out value="${seller.inn}"/></b>.
                    </p>
                </c:when>
                <c:when test="${seller.sellerVerificationStatus eq 'PENDING'}">
                    <p class="hint">
                        Заявка отправлена администратору и ожидает проверки.
                        Пока статус «На проверке», карточки создавать нельзя.
                    </p>
                </c:when>
                <c:otherwise>
                    <p class="hint" style="margin-bottom:12px">
                        Заполните реквизиты — заявка уйдёт администратору на проверку.
                    </p>
                    <c:if test="${seller.sellerVerificationStatus eq 'REJECTED'}">
                        <div class="banner banner--stop" style="margin-bottom:12px">
                            <span>!</span>
                            <div>Предыдущая заявка отклонена. Проверьте реквизиты и подайте снова.</div>
                        </div>
                    </c:if>
                    <form method="post" action="${ctx}/seller" class="form-grid">
                        <input type="hidden" name="action" value="verify">
                        <div class="form-row">
                            <label for="company">Компания или ИП</label>
                            <input class="field" id="company" name="company" maxlength="150" required
                                   value="<c:out value='${seller.company}'/>">
                        </div>
                        <div class="form-row">
                            <label for="inn">ИНН</label>
                            <input class="field" id="inn" name="inn" maxlength="12" required
                                   pattern="\d{10}|\d{12}" value="<c:out value='${seller.inn}'/>">
                            <span class="help">10 или 12 цифр</span>
                        </div>
                        <button class="btn btn--primary" type="submit">Отправить заявку</button>
                    </form>
                </c:otherwise>
            </c:choose>
        </div>

        <div class="card panel">
            <div class="section-title">Новая карточка агента</div>
            <c:choose>
                <c:when test="${seller.sellerVerificationStatus eq 'APPROVED'}">
                    <form method="post" action="${ctx}/seller" class="form-grid">
                        <input type="hidden" name="action" value="create-agent">
                        <div class="form-row">
                            <label for="title">Название</label>
                            <input class="field" id="title" name="title" maxlength="200" required
                                   placeholder="Ассистент по тендерам">
                        </div>
                        <div class="form-row">
                            <label for="description">Описание</label>
                            <textarea class="field" id="description" name="description" required
                                      placeholder="Что делает агент, для кого, ограничения"></textarea>
                        </div>
                        <div class="form-2">
                            <div class="form-row">
                                <label for="category">Категория</label>
                                <input class="field" id="category" name="category" required
                                       maxlength="100" placeholder="Аналитика">
                            </div>
                            <div class="form-row">
                                <label for="priceModel">Модель оплаты</label>
                                <select class="field" id="priceModel" name="priceModel">
                                    <option value="SUBSCRIPTION">Подписка</option>
                                    <option value="ONE_TIME">Разово</option>
                                    <option value="PER_REQUEST">За запрос</option>
                                </select>
                            </div>
                        </div>
                        <div class="form-row">
                            <label for="price">Цена, &#8381;</label>
                            <input class="field" id="price" name="price" type="number" min="0"
                                   step="0.01" required value="4900">
                        </div>
                        <button class="btn btn--primary" type="submit">
                            Создать и отправить на модерацию</button>
                    </form>
                </c:when>
                <c:otherwise>
                    <div class="banner banner--warn">
                        <span>&#9888;</span>
                        <div>Создание карточек доступно после верификации продавца.</div>
                    </div>
                </c:otherwise>
            </c:choose>
        </div>
    </div>

    <div class="card" style="margin-top:18px">
        <div class="panel-head">
            <h3>Мои карточки</h3>
            <span class="hint">таблица ai_agents</span>
        </div>

        <c:choose>
            <c:when test="${empty agents}">
                <div class="empty">
                    <div class="ico">&#128230;</div>
                    Карточек пока нет — создайте первую.
                </div>
            </c:when>
            <c:otherwise>
                <table class="table">
                    <thead>
                    <tr>
                        <th>Агент</th>
                        <th>Цена</th>
                        <th>Статус</th>
                        <th>Публикация</th>
                        <th style="text-align:right">Действие</th>
                    </tr>
                    </thead>
                    <tbody>
                    <c:forEach var="a" items="${agents}">
                        <tr>
                            <td>
                                <a class="strong" href="${ctx}/agent?id=${a.id}">
                                    <c:out value="${a.title}"/></a>
                                <div class="muted"><c:out value="${a.category}"/></div>
                                <c:if test="${not empty a.moderationComment}">
                                    <div class="muted" style="color:var(--red)">
                                        Модератор: <c:out value="${a.moderationComment}"/>
                                    </div>
                                </c:if>
                            </td>
                            <td class="muted">${a.priceLabel}</td>
                            <td><span class="${a.moderationBadge}">${a.moderationLabel}</span></td>
                            <td class="muted">${a.published ? 'опубликована' : 'скрыта'}</td>
                            <td>
                                <div class="actions">
                                    <c:if test="${a.moderationStatus eq 'DRAFT' or a.moderationStatus eq 'REJECTED'}">
                                        <form method="post" action="${ctx}/seller">
                                            <input type="hidden" name="action" value="submit-agent">
                                            <input type="hidden" name="agentId" value="${a.id}">
                                            <button class="btn btn--outline btn--sm" type="submit">
                                                На модерацию</button>
                                        </form>
                                    </c:if>
                                    <a class="btn btn--ghost btn--sm"
                                       href="${ctx}/agent?id=${a.id}">Открыть</a>
                                </div>
                            </td>
                        </tr>
                    </c:forEach>
                    </tbody>
                </table>
            </c:otherwise>
        </c:choose>
    </div>

    <div class="card" style="margin-top:18px">
        <div class="panel-head">
            <h3>Продажи</h3>
            <span class="hint">последние заказы по моим агентам</span>
        </div>
        <c:choose>
            <c:when test="${empty sales}">
                <div class="empty">Оплаченных заказов пока нет.</div>
            </c:when>
            <c:otherwise>
                <table class="table">
                    <thead>
                    <tr><th>Заказ</th><th>Покупатель</th><th>Агент</th><th>Сумма</th><th>Статус</th></tr>
                    </thead>
                    <tbody>
                    <c:forEach var="o" items="${sales}">
                        <tr>
                            <td class="muted">№ ${o.id}<br>${o.createdAtText}</td>
                            <td><c:out value="${o.buyerName}"/></td>
                            <td><c:out value="${o.agentTitle}"/></td>
                            <td class="strong">${o.amountLabel}</td>
                            <td><span class="${o.statusBadge}">${o.statusLabel}</span></td>
                        </tr>
                    </c:forEach>
                    </tbody>
                </table>
            </c:otherwise>
        </c:choose>
    </div>
</div>

<%@ include file="footer.jspf" %>
