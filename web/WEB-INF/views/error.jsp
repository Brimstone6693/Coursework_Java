<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" isErrorPage="true" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageSection" value="error"/>
<c:set var="pageTitle" value="Ошибка"/>
<%@ include file="header.jspf" %>

<div class="wrap page">
    <div class="card empty" style="padding:56px 24px">
        <div class="ico">&#9888;</div>
        <h2 style="font-size:20px;margin-bottom:8px">
            <c:choose>
                <c:when test="${not empty message}"><c:out value="${message}"/></c:when>
                <c:when test="${not empty pageContext.exception}">
                    Произошла ошибка при обработке запроса
                </c:when>
                <c:otherwise>Страница не найдена</c:otherwise>
            </c:choose>
        </h2>
        <p class="hint" style="margin-bottom:18px">
            Код ответа: ${pageContext.errorData.statusCode}.
            Попробуйте вернуться в каталог или войти в систему заново.
        </p>
        <c:if test="${not empty pageContext.exception}">
            <p class="hint" style="margin-bottom:18px">
                <c:out value="${pageContext.exception.message}"/>
            </p>
        </c:if>
        <div class="row" style="justify-content:center">
            <a class="btn btn--primary" href="${ctx}/catalog">В каталог</a>
            <a class="btn btn--outline" href="${ctx}/login">Войти</a>
        </div>
    </div>
</div>

<%@ include file="footer.jspf" %>
