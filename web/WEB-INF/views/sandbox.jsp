<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageSection" value="catalog"/>
<c:set var="pageTitle" value="Песочница"/>
<%@ include file="header.jspf" %>

<div class="wrap page">
    <div class="crumbs">
        <a href="${ctx}/catalog">Каталог</a><span>/</span>
        <a href="${ctx}/agent?id=${agent.id}"><c:out value="${agent.title}"/></a><span>/</span>
        Песочница
    </div>

    <div class="page-head">
        <div>
            <h1>Песочница · <c:out value="${agent.title}"/></h1>
            <p class="sub">
                Тестовый доступ без оплаты: ${sandboxSession.maxRequests} запросов
                и 15 минут на сессию.
            </p>
        </div>
        <div class="row">
            <span class="${sandboxSession.statusBadge}">${sandboxSession.statusLabel}</span>
            <c:if test="${sandboxSession.active}">
                <form method="post" action="${ctx}/sandbox">
                    <input type="hidden" name="session" value="${sandboxSession.id}">
                    <input type="hidden" name="action" value="close">
                    <button class="btn btn--outline btn--sm" type="submit">Завершить сессию</button>
                </form>
            </c:if>
        </div>
    </div>

    <c:if test="${not sandboxSession.active}">
        <div class="banner banner--stop" style="margin-bottom:16px">
            <span>&#9940;</span>
            <div>
                <b>Сессия закрыта.</b> Причина: <c:out value="${sandboxSession.closedReasonText}"/>.
                <a href="${ctx}/sandbox?agentId=${agent.id}">Начать новую сессию</a>
                или <a href="${ctx}/checkout?agentId=${agent.id}">оформить доступ</a>.
            </div>
        </div>
    </c:if>

    <div class="sandbox-shell">
        <div class="card chat">
            <div class="panel-head">
                <div class="row" style="gap:9px">
                    <span class="avatar" style="${agent.thumbStyle};border-radius:9px">${agent.glyph}</span>
                    <div>
                        <div style="font-size:13.5px;font-weight:650">
                            <c:out value="${agent.title}"/>
                        </div>
                        <div class="hint">сессия #SB-${sandboxSession.id} · демонстрационный режим</div>
                    </div>
                </div>
                <span class="hint">&#9201; <b id="timer">${sandboxSession.remainingText}</b></span>
            </div>

            <div class="chat-log" id="chat-log">
                <c:forEach var="m" items="${chat}">
                    <div class="msg ${m.mine ? 'msg--me' : ''}">
                        <div class="bubble"><c:out value="${m.text}"/></div>
                        <span class="stamp">${m.time}</span>
                    </div>
                </c:forEach>
            </div>

            <form method="post" action="${ctx}/sandbox" class="chat-input">
                <input type="hidden" name="session" value="${sandboxSession.id}">
                <input type="hidden" name="action" value="send">
                <input class="field" name="message" maxlength="1000" required
                       placeholder="${sandboxSession.active ? 'Спросите агента о его возможностях…' : 'Сессия закрыта'}"
                       ${sandboxSession.active ? '' : 'disabled'}>
                <button class="btn btn--primary" type="submit"
                        ${sandboxSession.active ? '' : 'disabled'}>Отправить</button>
            </form>
        </div>

        <aside class="stack">
            <div class="card panel">
                <div class="section-title">Лимиты сессии</div>
                <div class="stat-line">
                    <span>Запросы</span>
                    <b>${sandboxSession.requestsCount} / ${sandboxSession.maxRequests}</b>
                </div>
                <div class="limit-bar ${sandboxSession.progressPercent >= 100 ? 'stop' : (sandboxSession.progressPercent >= 66 ? 'warn' : '')}">
                    <i style="width:${sandboxSession.progressPercent}%"></i>
                </div>
                <div class="stat-line" style="margin-top:12px">
                    <span>Осталось времени</span>
                    <b id="timer-side">${sandboxSession.remainingText}</b>
                </div>
                <div class="stat-line">
                    <span>Начата</span><b>${sandboxSession.startedAtText}</b>
                </div>
                <div class="stat-line">
                    <span>Истекает</span><b>${sandboxSession.expiresAtText}</b>
                </div>
                <div class="hr"></div>
                <p class="hint">
                    Просроченные сессии закрывает фоновая задача каждую минуту:
                    статус меняется на EXPIRED автоматически.
                </p>
            </div>

            <div class="card panel">
                <div class="section-title">Дальше</div>
                <a class="btn btn--primary btn--block"
                   href="${ctx}/checkout?agentId=${agent.id}">Купить полный доступ</a>
                <a class="btn btn--outline btn--block" style="margin-top:8px"
                   href="${ctx}/agent?id=${agent.id}">Вернуться к карточке</a>
            </div>

            <c:if test="${not empty history}">
                <div class="card panel">
                    <div class="section-title">Мои сессии</div>
                    <c:forEach var="h" items="${history}">
                        <div class="audit-row">
                            <span class="act">#${h.id} · <c:out value="${h.agentTitle}"/></span>
                            <span class="det">${h.statusLabel}</span>
                        </div>
                    </c:forEach>
                </div>
            </c:if>
        </aside>
    </div>
</div>

<script>
    (function () {
        var left = ${sandboxSession.remainingSeconds};
        var active = ${sandboxSession.active};
        var timer = document.getElementById('timer');
        var side = document.getElementById('timer-side');
        var log = document.getElementById('chat-log');
        var reloaded = false;

        if (log) { log.scrollTop = log.scrollHeight; }

        function two(n) { return (n < 10 ? '0' : '') + n; }

        function tick() {
            var text = two(Math.floor(left / 60)) + ':' + two(left % 60);
            if (timer) { timer.textContent = text; }
            if (side) { side.textContent = text; }
            if (left <= 0) {
                if (active && !reloaded) {
                    reloaded = true;
                    window.location.reload();
                }
                return;
            }
            left -= 1;
        }

        tick();
        if (active) { setInterval(tick, 1000); }
    })();
</script>

<%@ include file="footer.jspf" %>
