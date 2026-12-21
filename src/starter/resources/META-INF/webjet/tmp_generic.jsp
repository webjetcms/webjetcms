<%@ page pageEncoding="UTF-8" contentType="text/html; charset=UTF-8" %>
<%@ taglib uri="/WEB-INF/iwcm.tld" prefix="iwcm" %>
<!doctype html>
<html>
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><iwcm:write name="doc_title"/></title>
    <style>
        body { max-width: 62rem; margin: auto; padding: 2rem; font: 1rem/1.6 system-ui, sans-serif }
        a { color: #155383 }
        img { max-width: 100%; height: auto }
        nav, footer { padding-block: 1rem; border-top: 1px solid #ccd4dc }
    </style>
</head>
<body>
    <header><iwcm:write name="doc_header"/></header>
    <nav><iwcm:write name="doc_menu"/></nav>
    <main><iwcm:write name="doc_data"/></main>
    <footer><iwcm:write name="doc_footer"/></footer>
    <iwcm:write name="after_body"/>
</body>
</html>
