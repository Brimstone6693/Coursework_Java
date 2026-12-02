<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageSection" value="catalog"/>
<c:set var="pageTitle" value="Каталог ИИ-агентов"/>
<%@ include file="header.jspf" %>

<div class="wrap page">
    <div class="page-head">
        <div>
            <h1>Каталог ИИ-агентов</h1>
            <p class="sub">Проверенные модератором агенты. Поиск, фильтры, сортировка и пагинация.</p>
        </div>
    </div>

    <div class="catalog">
        <aside class="filters card">
            <form method="get" action="${ctx}/catalog">
                <div class="filter-group">
                    <label for="q">Поиск</label>
                    <input class="field" id="q" name="q" placeholder="Название или описание"
                           value="<c:out value='${q}'/>">
                </div>

                <div class="filter-group">
                    <label for="category">Отрасль / задача</label>
                    <select class="field" id="category" name="category">
                        <option value="">Все категории</option>
                        <c:forEach var="cat" items="${categories}">
                            <option value="<c:out value='${cat}'/>"
                                ${category eq cat ? 'selected' : ''}><c:out value="${cat}"/></option>
                        </c:forEach>
                    </select>
                </div>

                <div class="filter-group">
                    <label for="model">Модель оплаты</label>
                    <select class="field" id="model" name="model">
                        <option value="">Любая</option>
                        <option value="ONE_TIME" ${model eq 'ONE_TIME' ? 'selected' : ''}>Разово</option>
                        <option value="SUBSCRIPTION" ${model eq 'SUBSCRIPTION' ? 'selected' : ''}>Подписка</option>
                        <option value="PER_REQUEST" ${model eq 'PER_REQUEST' ? 'selected' : ''}>За запрос</option>
                    </select>
                </div>

                <div class="filter-group">
                    <label>Цена, &#8381;</label>
                    <div class="row" style="gap:6px;flex-wrap:nowrap">
                        <input class="field" name="min" type="number" min="0" placeholder="от"
                               value="<c:out value='${min}'/>">
                        <span class="hint">—</span>
                        <input class="field" name="max" type="number" min="0" placeholder="до"
                               value="<c:out value='${max}'/>">
                    </div>
                </div>

                <div class="filter-group">
                    <label for="sort">Сортировка</label>
                    <select class="field" id="sort" name="sort">
                        <option value="rating" ${sort eq 'rating' ? 'selected' : ''}>По рейтингу</option>
                        <option value="price_asc" ${sort eq 'price_asc' ? 'selected' : ''}>Сначала дешёвые</option>
                        <option value="price_desc" ${sort eq 'price_desc' ? 'selected' : ''}>Сначала дорогие</option>
                        <option value="new" ${sort eq 'new' ? 'selected' : ''}>Сначала новые</option>
                    </select>
                </div>

                <div class="filter-group">
                    <button class="btn btn--primary btn--block" type="submit">Применить</button>
                    <a class="btn btn--ghost btn--block btn--sm" style="margin-top:6px"
                       href="${ctx}/catalog">Сбросить</a>
                </div>
            </form>
        </aside>

        <div>
            <div class="row" style="margin-bottom:12px">
                <span class="hint">Найдено <b>${total}</b></span>
            </div>

            <c:choose>
                <c:when test="${empty agents}">
                    <div class="card empty">
                        <div class="ico">&#128269;</div>
                        Ничего не нашлось. Попробуйте изменить фильтры.
                    </div>
                </c:when>
                <c:otherwise>
                    <div class="grid-agents">
                        <c:forEach var="a" items="${agents}">
                            <a class="agent-card" href="${ctx}/agent?id=${a.id}">
                                <div class="agent-thumb" style="${a.thumbStyle}">
                                    <span style="font-size:18px;margin-right:8px">${a.glyph}</span>
                                    <c:out value="${a.category}"/>
                                </div>
                                <div class="agent-body">
                                    <h3><c:out value="${a.title}"/></h3>
                                    <p class="agent-desc"><c:out value="${a.description}"/></p>
                                    <div class="agent-meta">
                                        <span class="price">${a.priceLabel}
                                            <small><c:out value="${a.priceUnit}"/></small></span>
                                        <span class="rating">
                                            <span class="star">&#9733;</span>
                                            <b>${a.ratingText}</b>
                                            <c:if test="${a.reviewsCount > 0}">(${a.reviewsCount})</c:if>
                                        </span>
                                    </div>
                                </div>
                            </a>
                        </c:forEach>
                    </div>

                    <c:if test="${pages > 1}">
                        <div class="pager">
                            <c:forEach var="i" begin="1" end="${pages}">
                                <c:url var="pageUrl" value="/catalog">
                                    <c:param name="q" value="${q}"/>
                                    <c:param name="category" value="${category}"/>
                                    <c:param name="model" value="${model}"/>
                                    <c:param name="min" value="${min}"/>
                                    <c:param name="max" value="${max}"/>
                                    <c:param name="sort" value="${sort}"/>
                                    <c:param name="page" value="${i}"/>
                                </c:url>
                                <c:choose>
                                    <c:when test="${i eq page}">
                                        <span class="on">${i}</span>
                                    </c:when>
                                    <c:otherwise>
                                        <a href="${pageUrl}">${i}</a>
                                    </c:otherwise>
                                </c:choose>
                            </c:forEach>
                        </div>
                    </c:if>
                </c:otherwise>
            </c:choose>
        </div>
    </div>
</div>

<%@ include file="footer.jspf" %>
