<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageSection" value="login"/>
<c:set var="pageTitle" value="Вход"/>
<%@ include file="header.jspf" %>

<div class="wrap page">
    <div class="auth">
        <div class="card panel">
            <h1 style="font-size:22px;margin-bottom:6px">Вход в аккаунт</h1>
            <p class="hint" style="margin-bottom:18px">Единый вход для покупателей, продавцов и администраторов.</p>

            <div class="auth-tabs">
                <a class="on" href="${ctx}/login">Вход</a>
                <a href="${ctx}/register">Регистрация</a>
            </div>

            <c:if test="${not empty error}">
                <div class="flash flash--err"><span>!</span><span><c:out value="${error}"/></span></div>
            </c:if>

            <form method="post" action="${ctx}/login" class="form-grid">
                <input type="hidden" name="next" value="<c:out value='${next}'/>">
                <div class="form-row">
                    <label for="email">E-mail</label>
                    <input class="field" id="email" name="email" type="email" required autofocus
                           value="<c:out value='${email}'/>" placeholder="buyer@agenthub.ru">
                </div>
                <div class="form-row">
                    <label for="password">Пароль</label>
                    <input class="field" id="password" name="password" type="password" required>
                </div>
                <button class="btn btn--primary btn--block" type="submit">Войти</button>
            </form>

            <div class="demo-note">
                Демонстрационные учётные записи:<br>
                <code>buyer@agenthub.ru / buyer123</code> — покупатель<br>
                <code>seller@agenthub.ru / seller123</code> — продавец<br>
                <code>admin@agenthub.ru / admin123</code> — администратор
            </div>
        </div>

        <aside class="auth-side">
            <div>
                <h2>Найдите ИИ-агента под свою задачу</h2>
                <p>Проверенные продавцы, бесплатный тест в песочнице и открытые отзывы.</p>
                <ul>
                    <li>&#10003; Тестирование агента до оплаты</li>
                    <li>&#10003; Верификация каждого продавца</li>
                    <li>&#10003; Ручная модерация карточек и отзывов</li>
                </ul>
            </div>
            <div style="font-size:12px;opacity:.85">Курсовая работа · 7 бизнес-процессов на бэкенде</div>
        </aside>
    </div>
</div>

<%@ include file="footer.jspf" %>
