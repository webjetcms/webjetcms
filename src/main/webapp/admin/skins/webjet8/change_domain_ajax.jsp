<%
sk.iway.iwcm.Encoding.setResponseEnc(request, response, "text/html");
%><%@ page pageEncoding="utf-8" import="sk.iway.iwcm.*,sk.iway.iwcm.branch.BranchAccess,sk.iway.iwcm.system.cluster.ClusterDB,org.springframework.web.server.ResponseStatusException" %>
<%
String domain = Tools.getParameter(request, "domain");
if (!ClusterDB.isPublicNode() && BranchAccess.isEnabled()) {
    try {
        new BranchAccess().changeDomain(request, domain);
    } catch (ResponseStatusException ex) {
        response.sendError(ex.getStatusCode().value(), ex.getReason());
    }
} else if (Tools.isNotEmpty(domain)) session.setAttribute("preview.editorDomainName", domain);
%>
