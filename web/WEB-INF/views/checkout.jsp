<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageSection" value="catalog"/>
<c:set var="pageTitle" value="Оформление заказа"/>
<%@ include file="header.jspf" %>

<div class="wrap page">
    <div class="crumbs">
        <a href="${ctx}/catalog">Каталог</a><span>/</span>
        <a href="${ctx}/agent?id=${agent.id}"><c:out value="${agent.title}"/></a><span>/</span>
        Оформление
    </div>

    <div class="steps">
        <span class="step done"><span class="num">&#10003;</span>Заказ создан</span>
        <span class="line"></span>
        <span class="step on"><span class="num">2</span>Оплата</span>
        <span class="line"></span>
        <span class="step"><span class="num">3</span>Доступ</span>
    </div>

    <div class="checkout">
        <div class="stack">
            <div class="card panel" style="display:flex;justify-content:space-between;gap:14px;align-items:center;flex-wrap:wrap">
                <div class="row" style="gap:12px">
                    <span class="avatar" style="${agent.thumbStyle};border-radius:10px;width:44px;height:44px;font-size:20px">${agent.glyph}</span>
                    <div>
                        <div style="font-size:15px;font-weight:650"><c:out value="${agent.title}"/></div>
                        <div class="hint"><c:out value="${agent.category}"/> ·
                            <c:out value="${agent.sellerName}"/></div>
                    </div>
                </div>
                <span class="${order.statusBadge}">${order.statusLabel}</span>
            </div>

            <form method="post" action="${ctx}/checkout" class="card">
                <input type="hidden" name="orderId" value="${order.id}">
                <div class="panel-head">
                    <h3>Способ оплаты</h3>
                    <span class="hint">единый биллинг (демо-режим)</span>
                </div>
                <div class="panel stack">
                    <div class="pay-methods">
                        <label class="pay-method">
                            <input type="radio" name="method" value="card" checked>
                            <span>
                                <span class="name">Банковская карта</span><br>
                                <span class="desc">Visa, Mastercard, МИР</span>
                            </span>
                        </label>
                        <label class="pay-method">
                            <input type="radio" name="method" value="sbp">
                            <span>
                                <span class="name">СБП</span><br>
                                <span class="desc">По QR-коду в приложении банка</span>
                            </span>
                        </label>
                        <label class="pay-method">
                            <input type="radio" name="method" value="invoice">
                            <span>
                                <span class="name">Счёт для юрлица</span><br>
                                <span class="desc">Доступ после поступления средств</span>
                            </span>
                        </label>
                    </div>

                    <div class="banner banner--info">
                        <span>&#8505;</span>
                        <div>
                            После успешной оплаты заказ переходит в <b>ACTIVE</b>,
                            доступ к агенту выдаётся автоматически, продавец получает
                            уведомление в кабинете.
                        </div>
                    </div>

                    <button class="btn btn--primary" type="submit">Оплатить ${order.amountLabel}</button>
                </div>
            </form>
        </div>

        <aside class="card panel" style="position:sticky;top:calc(var(--topbar) + 16px)">
            <div class="section-title">Итого</div>
            <div class="summary-row"><span>Заказ</span><b>№ ${order.id}</b></div>
            <div class="summary-row"><span>Агент</span><b><c:out value="${agent.title}"/></b></div>
            <div class="summary-row"><span>Тариф</span><b><c:out value="${order.typeLabel}"/></b></div>
            <div class="summary-row"><span>Цена агента</span><b>${agent.priceLabel}</b></div>
            <div class="summary-row total"><span>К оплате</span><b>${order.amountLabel}</b></div>
            <p class="hint" style="margin-top:12px;text-align:center">
                Сумма зафиксирована на момент оформления заказа.<br>
                Демо-режим: реальное списание не производится.
            </p>
        </aside>
    </div>
</div>

<%@ include file="footer.jspf" %>
