<%@ page pageEncoding="utf-8" import="sk.iway.iwcm.Constants,sk.iway.iwcm.system.stripes.CSRF" %>
<%@ taglib uri="/WEB-INF/iwcm.tld" prefix="iwcm" %>
<%
request.setAttribute("cmpName", "users.gauth");
%>
<%@ include file="layout_top_dialog.jsp" %>

<script type="text/javascript" src="/admin/scripts/qrcode.js"></script>

<div class="padding10">
    <p><iwcm:text key="user.gauth.instructions"/></p>
    <p>
        <label><input type="checkbox" id="gauthCheckbox" disabled/> <iwcm:text key="user.gauth.enable"/></label>
        <button type="button" class="btn btn-default" id="replaceDevice" style="display:none"><iwcm:text key="user.gauth.replace"/></button>
    </p>
    <div id="deviceSetup" style="display:none">
        <div id="qrImage"></div>
        <p><iwcm:text key="user.gauth.instructions2"/> <strong id="secret"></strong></p>
    </div>
    <form id="gauthForm" method="post" action="/admin/users/2factorauth" style="display:none">
        <%=CSRF.getCsrfTokenInputFiled(session)%>
        <input type="hidden" name="action" id="gauthAction"/>
        <% if (!Constants.getBoolean("2factorAuthAllowEnrollmentWithoutPassword")) { %>
        <p id="passwordRow">
            <label for="currentPassword"><iwcm:text key="user.gauth.currentPassword"/></label>
            <input id="currentPassword" name="password" disabled type="password" autocomplete="current-password" required/>
        </p>
        <% } %>
        <p id="currentCodeRow">
            <label for="currentCode"><iwcm:text key="user.gauth.currentCode"/></label>
            <input id="currentCode" name="currentCode" disabled type="text" inputmode="numeric" pattern="[0-9]{6}" maxlength="6" autocomplete="off" required/>
        </p>
        <p id="newCodeRow">
            <label for="newCode"><iwcm:text key="user.gauth.newCode"/></label>
            <input id="newCode" name="newCode" disabled type="text" inputmode="numeric" pattern="[0-9]{6}" maxlength="6" autocomplete="off" required/>
        </p>
        <strong><iwcm:text key="user.gauth.clickOkToConfirm"/></strong>
    </form>
    <p id="gauthError" role="alert" class="text-danger" style="display:none"></p>
    <span id="reloadMessage" style="display:none"><iwcm:text key="user.gauth.reload"/></span>
</div>

<script type="text/javascript">
resizeDialog(990, 720);

// The dialog's OK button is outside the form.
function Ok() {
    document.getElementById("gauthForm").requestSubmit();
}

$(function() {
    const form = $("#gauthForm");
    const endpoint = form.attr("action");
    const checkbox = $("#gauthCheckbox");
    const required = <%=Constants.getBoolean("isGoogleAuthRequiredForAdmin")%>;
    let enabled = false;
    let busy = true;

    function setBusy(value) {
        busy = value;
        $("#btnOk, #replaceDevice").prop("disabled", busy);
        checkbox.prop("disabled", busy || (enabled && required));
        if ($.uniform) $.uniform.update("#gauthCheckbox");
    }

    function showReloadMessage() {
        $("#gauthError").text($("#reloadMessage").text()).show();
    }

    function showField(row, active) {
        $(row).toggle(active).find("input").prop("disabled", !active);
    }

    function selectAction(action) {
        const setup = action === "enable" || action === "replace";
        form[0].reset();
        $("#gauthAction").val(action);
        $("#gauthError, #deviceSetup").hide();
        $("#qrImage").empty().removeAttr("title");
        $("#secret").empty();
        $("#replaceDevice").toggle(enabled && !action);
        form.toggle(!!action);
        showField("#passwordRow", action === "enable");
        showField("#currentCodeRow", action === "disable" || action === "replace");
        showField("#newCodeRow", setup);

        if (!setup) return;
        setBusy(true);
        $.ajax({url: endpoint + "New", cache: false, dataType: "json"}).done(function(data) {
            $("#deviceSetup").show();
            $("#secret").text(data.secret);
            new QRCode(document.getElementById("qrImage"), {
                text: data.url, width: 240, height: 240, correctLevel: QRCode.CorrectLevel.H
            });
            setBusy(false);
        }).fail(showReloadMessage);
    }

    form.on("submit", function(event) {
        event.preventDefault();
        if (busy) return;
        if (!$("#gauthAction").val()) return window.close();

        setBusy(true);
        $("#gauthError").hide();
        $.post(endpoint, form.serialize(), function(message) {
            if (message === "") return window.close();
            form[0].reset();
            $("#gauthError").text(message).show();
            setBusy(false);
        }, "text").fail(showReloadMessage);
    });

    checkbox.on("change", function() {
        if (this.checked === enabled) selectAction("");
        else selectAction(this.checked ? "enable" : "disable");
    });
    $("#replaceDevice").on("click", function() {
        selectAction("replace");
    });

    setBusy(true);
    $.ajax({url: endpoint, cache: false, dataType: "text"}).done(function(status) {
        if (status !== "" && status !== "true") return showReloadMessage();
        enabled = status === "true";
        checkbox.prop("checked", enabled);
        selectAction("");
        setBusy(false);
    }).fail(showReloadMessage);
});
</script>

<%@ include file="layout_bottom_dialog.jsp" %>
