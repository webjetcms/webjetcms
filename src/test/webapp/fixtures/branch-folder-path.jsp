<%@ page pageEncoding="utf-8" contentType="text/html; charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="iwcm" uri="/WEB-INF/iwcm.tld" %>
<!doctype html>
<html lang="sk">
<head><title><c:out value="${docDetails.title}"/></title></head>
<body>
    <p id="folder-path"><c:out value="${docDetails.fileName}"/></p>
    <iwcm:write name="doc_data"/>
</body>
</html>
