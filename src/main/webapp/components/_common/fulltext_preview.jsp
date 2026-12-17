<%@ page pageEncoding="utf-8" %><%

sk.iway.iwcm.Encoding.setResponseEnc(request, response, "text/html");

request.setAttribute("isPreview", Boolean.TRUE);

Object spamProtectionDisable = request.getAttribute("spamProtectionDisable");
request.setAttribute("spamProtectionDisable", "1");

%><%@ taglib uri="/WEB-INF/iwcm.tld" prefix="iwcm"

%><iwcm:write name="fulltext_preview"/><%

if (spamProtectionDisable==null) request.removeAttribute("spamProtectionDisable");
%>
