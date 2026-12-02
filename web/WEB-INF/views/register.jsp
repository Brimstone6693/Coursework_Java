<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageSection" value="register"/>
<c:set var="pageTitle" value="Регистрация"/>
<%@ include file="header.jspf" %>

<div class="wrap page">
    <div class="auth">
        <div class="card panel">
            <h1 style="font-size:22px;margin-bottom:6px">Создание аккаунта</h1>
            <p class="hint" style="margin-bottom:18px">
                Покупатель сразу получает доступ к каталогу. Продавцу после регистрации
                нужно пройти верификацию.
            </p>

            <div class="auth-tabs">
                <a href="${ctx}/login">Вход</a>
                <a class="on" href="${ctx}/register">Регистрация</a>
            </div>

            <c:if test="${not empty error}">
                <div class="flash flash--err"><span>!</span><span><c:out value="${error}"/></span></div>
            </c:if>

            <form method="post" action="${ctx}/register" class="form-grid">
                <div class="form-row">
                    <label for="fullName">Имя или название компании</label>
                    <input class="field" id="fullName" name="fullName" required maxlength="150"
                           value="<c:out value='${fullName}'/>" placeholder="Иван Петров">
                </div>
                <div class="form-row">
                    <label for="email">E-mail</label>
                    <input class="field" id="email" name="email" type="email" required
                           value="<c:out value='${email}'/>" placeholder="you@example.ru">
                </div>
                <div class="form-row">
                    <label for="password">Пароль</label>
                    <input class="field" id="password" name="password" type="password"
                           required minlength="6">
                    <span class="help">Не короче 6 символов. Хранится только хеш PBKDF2.</span>
                </div>
                <div class="form-2">
                    <div class="form-row">
                        <label for="role">Роль</label>
                        <select class="field" id="role" name="role">
                            <option value="BUYER" ${role eq 'SELLER' ? '' : 'selected'}>Покупатель</option>
                            <option value="SELLER" ${role eq 'SELLER' ? 'selected' : ''}>Продавец</option>
                        </select>
                    </div>
                    <div class="form-row">
                        <label for="company">Компания (для продавца)</label>
                        <input class="field" id="company" name="company" maxlength="150"
                               value="<c:out value='${company}'/>" placeholder="ИП Иванов">
                    </div>
                </div>
                <button class="btn btn--primary btn--block" type="submit">Зарегистрироваться</button>
            </form>
        </div>

        <aside class="auth-side">
            <div>
                <h2>Продавайте ИИ-агентов</h2>
                <p>Разместите карточку агента, пройдите модерацию и получайте заказы
                    через единый биллинг платформы.</p>
                <ul>
                    <li>&#10003; Верификация продавца перед публикацией</li>
                    <li>&#10003; Модерация карточек и отзывов</li>
                    <li>&#10003; Автоматический пересчёт рейтинга</li>
                </ul>
            </div>
            <div style="font-size:12px;opacity:.85">AgentHub · учебный проект</div>
        </aside>
    </div>
</div>

<%@ include file="footer.jspf" %>
