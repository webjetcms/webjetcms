<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"
    import="sk.iway.iwcm.PageLng,sk.iway.iwcm.branch.BranchContext,sk.iway.iwcm.system.stripes.CSRF,sk.iway.iwcm.i18n.Prop,org.springframework.web.util.HtmlUtils" %><%
    Prop prop = Prop.getInstance(request);
    String title = prop.getText("branches.section.production.js");
    BranchContext selection = (BranchContext) request.getAttribute("productionSelection");
    String backUrl = request.getContextPath() + "/admin/v9/webpages/web-pages-list/";
%><!doctype html>
<html lang="<%= HtmlUtils.htmlEscape(PageLng.getUserLng(request)) %>">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><%= HtmlUtils.htmlEscape(title) %> | WebJET CMS</title>
    <link rel="stylesheet" href="<%= request.getContextPath() %>/admin/v9/dist/css/main.style.css">
    <style>
        dialog { position: fixed; inset: 0; margin: auto; width: min(30rem, calc(100vw - 2rem)); color: var(--bs-body-color); }
        dialog::backdrop { background: rgba(19, 21, 27, .45); }
    </style>
</head>
<body>
    <dialog open id="branch-section-dialog" class="p-4 border rounded" aria-labelledby="branch-section-heading" aria-describedby="branch-section-message">
        <h1 id="branch-section-heading" class="h4"><%= HtmlUtils.htmlEscape(title) %></h1>
        <p id="branch-section-message"><%= HtmlUtils.htmlEscape(prop.getText("branches.section.confirm.js", (String) request.getAttribute("productionBranchName"))) %></p>
        <p hidden role="alert"><%= HtmlUtils.htmlEscape(prop.getText("branches.section.failed.js")) %></p>
        <div class="d-flex flex-wrap gap-2">
            <a class="btn btn-outline-secondary" href="<%= backUrl %>" autofocus><%= HtmlUtils.htmlEscape(prop.getText("branches.section.back.js")) %></a>
            <button type="button" class="btn btn-primary" data-csrf="<%= HtmlUtils.htmlEscape(CSRF.getCsrfToken(session, true)) %>"><%= HtmlUtils.htmlEscape(prop.getText("branches.section.continue.js")) %></button>
        </div>
    </dialog>
    <script>
        const dialog = document.querySelector('dialog');
        dialog.close();
        dialog.showModal();
        const proceed = dialog.querySelector('button');
        proceed.onclick = async () => {
            proceed.disabled = true;
            try {
                const response = await fetch('<%= request.getContextPath() %>/admin/rest/branches/context', {
                    method: 'POST',
                    headers: {'Content-Type': 'application/json', 'X-CSRF-Token': proceed.dataset.csrf},
                    body: JSON.stringify({branchId: 0, expectedDomainId: <%= selection.domainId() %>, expectedBranchId: <%= selection.branchId() %>})
                });
                if (!response.ok || (await response.json()).branchId !== 0) throw new Error();
                const target = new URL(location.href);
                if (target.searchParams.has('branchId')) {
                    target.searchParams.delete('branchId');
                    target.searchParams.delete('branchDomain');
                }
                if (window === window.top && target.href === location.href) location.reload();
                else window.top.location.assign(target.href);
            } catch {
                dialog.querySelector('[role="alert"]').hidden = false;
                proceed.disabled = false;
            }
        };
        dialog.addEventListener('cancel', () => location.assign(dialog.querySelector('.btn-outline-secondary').href));
    </script>
</body>
</html>
