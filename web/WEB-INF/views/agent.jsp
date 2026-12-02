<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageSection" value="catalog"/>
<c:set var="pageTitle" value="${agent.title}"/>
<%@ include file="header.jspf" %>

<div class="wrap page">
    <div class="crumbs">
        <a href="${ctx}/catalog">Каталог</a>
        <span>/</span>
        <c:out value="${agent.category}"/>
        <span>/</span>
        <c:out value="${agent.title}"/>
    </div>

    <div class="detail">
        <div class="stack">
            <div class="hero" style="${agent.thumbStyle}">
                <div class="cat"><c:out value="${agent.category}"/></div>
                <h1><c:out value="${agent.title}"/></h1>
                <p><c:out value="${agent.description}"/></p>
                <div class="hero-stats">
                    <div><b>${agent.ratingText}</b>рейтинг</div>
                    <div><b>${agent.reviewsCount}</b>отзывов</div>
                    <div><b><c:out value="${agent.sellerName}"/></b>продавец</div>
                </div>
            </div>

            <c:if test="${agent.moderationStatus ne 'APPROVED' or not agent.published}">
                <div class="banner banner--warn">
                    <span>&#9888;</span>
                    <div>
                        Карточка не опубликована:
                        <span class="${agent.moderationBadge}">${agent.moderationLabel}</span>
                        <c:if test="${not empty agent.moderationComment}">
                            <br><b>Комментарий модератора:</b>
                            <c:out value="${agent.moderationComment}"/>
                        </c:if>
                        <c:if test="${owner}">
                            <br><a href="${ctx}/seller">Отправить на модерацию в кабинете</a>
                        </c:if>
                    </div>
                </div>
            </c:if>

            <div class="card">
                <div class="panel-head">
                    <h3>Описание</h3>
                    <span class="hint">данные карточки</span>
                </div>
                <div class="panel">
                    <p style="font-size:14px;color:var(--ink-soft);line-height:1.6">
                        <c:out value="${agent.description}"/>
                    </p>
                </div>
            </div>

            <div class="card">
                <div class="panel-head">
                    <h3>Отзывы</h3>
                    <span class="hint">опубликованных: ${agent.reviewsCount}</span>
                </div>
                <div class="panel">
                    <c:choose>
                        <c:when test="${empty reviews}">
                            <div class="empty" style="padding:22px">
                                <div class="ico">&#128172;</div>
                                Пока нет опубликованных отзывов. Отзыв появляется после
                                завершения заказа и проверки модератором.
                            </div>
                        </c:when>
                        <c:otherwise>
                            <c:forEach var="r" items="${reviews}">
                                <div class="review">
                                    <span class="avatar"><c:out value="${r.buyerInitial}"/></span>
                                    <div style="flex:1">
                                        <div class="row" style="gap:8px">
                                            <span class="who"><c:out value="${r.buyerName}"/></span>
                                            <span class="when">${r.createdAtText}</span>
                                        </div>
                                        <div class="stars">${r.stars}</div>
                                        <p class="text"><c:out value="${r.comment}"/></p>
                                    </div>
                                </div>
                            </c:forEach>
                        </c:otherwise>
                    </c:choose>
                </div>
            </div>
        </div>

        <aside class="buy-box card">
            <div class="amount">${agent.priceLabel}
                <small><c:out value="${agent.priceUnit}"/></small></div>
            <div class="hr"></div>
            <c:choose>
                <c:when test="${agent.moderationStatus eq 'APPROVED' and agent.published}">
                    <a class="btn btn--primary btn--block"
                       href="${ctx}/checkout?agentId=${agent.id}">Купить доступ</a>
                    <a class="btn btn--outline btn--block" style="margin-top:8px"
                       href="${ctx}/sandbox?agentId=${agent.id}">Попробовать в песочнице</a>
                </c:when>
                <c:otherwise>
                    <div class="banner banner--warn">
                        Покупка недоступна: карточка не опубликована.
                    </div>
                </c:otherwise>
            </c:choose>
            <div class="hr"></div>
            <p class="hint">
                Тестирование бесплатно: 15 минут и до 6 запросов. Оплата через единый биллинг,
                доступ выдаётся сразу после подтверждения платежа.
            </p>
        </aside>
    </div>
</div>

<%@ include file="footer.jspf" %>
