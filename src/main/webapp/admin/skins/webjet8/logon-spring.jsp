<%@ page pageEncoding="utf-8"
import="sk.iway.iwcm.*,sk.iway.iwcm.i18n.*"
%><%@ taglib uri="/WEB-INF/iwcm.tld" prefix="iwcm"
%><%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"
%><%@ taglib prefix="form" uri="http://www.springframework.org/tags/form"
%><%

    pageContext.setAttribute("environment", new sk.iway.iwcm.admin.layout.EnvironmentBadge());
    pageContext.setAttribute("loginLocationUrl", sk.iway.iwcm.users.devices.AdminLoginLocation.getLookupUrl(request));
    pageContext.setAttribute("loginLocationCsrf", sk.iway.iwcm.system.stripes.CSRF.getCsrfToken(session, true));

    String lng = Prop.getLng(request, false);
    Prop prop = Prop.getInstance(request);
    String brandSuffix = InitServlet.getBrandSuffix();
    //brandSuffix = "net";
    String title = prop.getText("logon.welcome.title");
    String subtitle = prop.getText("logon.welcome.subtitle");
    try {
        //get texts from logon.welcome.titles, split by lines and then by ;, get random line into title and subtitle
        String[] lines = prop.getText("logon.welcome.titles."+brandSuffix).split("\n");
        if (lines.length>0) {
            int index = (int)(Math.random()*lines.length);
            int id = Tools.getIntValue(request.getParameter("id"), -1);
            if (id!=-1 && id<lines.length) {
                index = id;
            }
            String[] parts = lines[index].split(";");
            if (parts.length==2) {
                title = parts[0];
                subtitle = parts[1];
            }
        }
    } catch (Exception e) {

    }
    pageContext.setAttribute("title", title);
    pageContext.setAttribute("subtitle", subtitle);

    pageContext.setAttribute("lng", lng);

    request.setAttribute("isOAuth2Enabled", Tools.isNotEmpty(Constants.getString("oauth2_clients")));
%><!DOCTYPE html>
<html lang="<%= sk.iway.iwcm.PageLng.getUserLngIso(lng) %>">
<head>
    <meta http-equiv="Content-type" content="text/html;charset=<%=(String)request.getAttribute("SetCharacterEncodingFilter.encoding")%>" >
    <title><c:if test="${environment.visible}">[<c:out value="${environment.name}"/>] </c:if>WebJET CMS</title>
    <meta http-equiv="X-UA-Compatible" content="IE=edge">
    <meta content="width=device-width, initial-scale=1.0" name="viewport"/>
    <meta content="www.interway.sk" name="author"/>

    <iwcm:combine type="css" set="adminStandardCss" />
    <iwcm:combine type="css" set="/admin/skins/webjet8/assets/admin/pages/css/login-soft.css" combine="false"/>

    <style><%=FileTools.readFileContent("/admin/v9/dist/css/environment.css")%></style>

    <link rel="shortcut icon" href="/admin/skins/webjet8/assets/global/img/wj/favicon-cms.ico"/>

    <c:if test="${not empty loginLocationUrl}">
        <script src="/admin/scripts/login-location.js" data-lookup-url="<c:out value='${loginLocationUrl}'/>"
            data-save-url="/admin/logon/location/" data-csrf="<c:out value='${loginLocationCsrf}'/>"></script>
    </c:if>
    <iwcm:combine type="js" set="adminJqueryJs" />

    <script type="text/javascript">
        <!--
        if (parent.frames.length > 0){
            parent.location.href = location.href
        }

        function selectLanguage(select){
            if (select.form.username.value=="" && select.form.password.value==""){
                window.location.href="?language="+select.value;
            }
        }

        function setLoginName(){

            el = document.getElementById("sendPasswd");
            if (el!=null){
                if (document.logonForm.username.value != null){
                    document.f_passwd.loginName.value = document.logonForm.username.value;
                }
            }
        }

        function doOauthLogon(url) {
            // Set admin login flag in session before redirecting to OAuth2 provider
            $.get("/admin/logon/setadmin/").always(function() {
                window.location.href = url;
            });
        }

        function checkPasskeyAvailability() {
            // Hide passkey button if WebAuthn API is not available (e.g. insecure context, TLS errors)
            if (!window.PublicKeyCredential) {
                document.getElementById('passkey-login-btn-wrapper')?.style?.setProperty('display', 'none');
                return;
            }
            // Additionally check platform authenticator availability
            PublicKeyCredential.isUserVerifyingPlatformAuthenticatorAvailable()
                .then(function(available) {
                    if (available) {
                        document.getElementById('passkey-login-btn-wrapper')?.style?.setProperty('display', 'block');
                    }
                })
                .catch(function() {
                    document.getElementById('passkey-login-btn-wrapper')?.style?.setProperty('display', 'none');
                });
        }

        function showPasskeyError(message) {
            var wrapper = document.getElementById('passkey-error-wrapper');
            if (wrapper) {
                wrapper.style.display = 'block';
                requestAnimationFrame(function() {
                    wrapper.querySelector('span').textContent = message;
                });
            }
        }

        function showPasskeyInfo() {
            var wrapper = document.getElementById('passkey-info-wrapper');
            if (wrapper) {
                wrapper.style.display = 'block';
            }
        }

        function doPasskeyLogon() {
            document.getElementById('passkey-error-wrapper')?.style?.setProperty('display', 'none');
            // PassKey authentication flow using Spring Security WebAuthn endpoints
            fetch('/webauthn/authenticate/options', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({})
            })
            .then(function(response) {
                if (!response.ok) throw new Error('Failed to get authentication options');
                return response.json();
            })
            .then(function(options) {
                // Convert base64url strings to ArrayBuffers
                options.challenge = base64urlToBuffer(options.challenge);
                if (options.allowCredentials) {
                    options.allowCredentials = options.allowCredentials.map(function(cred) {
                        cred.id = base64urlToBuffer(cred.id);
                        return cred;
                    });
                }
                return navigator.credentials.get({ publicKey: options });
            })
            .then(function(credential) {
                // Send the assertion to the server
                var body = {
                    id: credential.id,
                    rawId: bufferToBase64url(credential.rawId),
                    response: {
                        authenticatorData: bufferToBase64url(credential.response.authenticatorData),
                        clientDataJSON: bufferToBase64url(credential.response.clientDataJSON),
                        signature: bufferToBase64url(credential.response.signature),
                        userHandle: credential.response.userHandle ? bufferToBase64url(credential.response.userHandle) : null
                    },
                    type: credential.type,
                    authenticatorAttachment: credential.authenticatorAttachment,
                    clientExtensionResults: credential.getClientExtensionResults()
                };
                return fetch('/login/webauthn', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify(body)
                });
            })
            .then(function(response) {
                if (response.ok || response.redirected) {
                    window.location.href = response.url || '/admin/v9/';
                } else {
                    throw new Error('PassKey authentication failed');
                }
            })
            .catch(function(error) {
                console.error('PassKey authentication error:', error);
                if (error.name === 'NotAllowedError') {
                    // Check if it's a TLS certificate error (not just user cancellation)
                    if (error.message && (error.message.indexOf('TLS') !== -1 || error.message.indexOf('certificate') !== -1 || error.message.indexOf('certificate errors') !== -1)) {
                        showPasskeyError('<iwcm:text key="passkey.logon.error.tls" />');
                    } else {
                        // User cancelled or has no passkey registered - show setup hint
                        showPasskeyInfo();
                    }
                } else {
                    showPasskeyError('<iwcm:text key="passkey.logon.error" />');
                }
            });
        }

        function base64urlToBuffer(base64url) {
            var base64 = base64url.replace(/-/g, '+').replace(/_/g, '/');
            var padding = '='.repeat((4 - base64.length % 4) % 4);
            var binary = atob(base64 + padding);
            var bytes = new Uint8Array(binary.length);
            for (var i = 0; i < binary.length; i++) {
                bytes[i] = binary.charCodeAt(i);
            }
            return bytes.buffer;
        }

        function bufferToBase64url(buffer) {
            var bytes = new Uint8Array(buffer);
            var binary = '';
            for (var i = 0; i < bytes.length; i++) {
                binary += String.fromCharCode(bytes[i]);
            }
            return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
        }

        //-->
    </script>
</head>
<body id="login" class="login">
<a href="#main-content" class="skip-link"><iwcm:text key="admin.skipToMainContent"/></a>

<div class="welcome-title">
    <h1><c:out value="${title}"/></h1>
    <h2><c:out value="${subtitle}"/></h2>
</div>

<!-- LOGIN CONTENT Start -->
<main class="container" id="main-content" tabindex="-1">
    <div class="container-inner">
        <div class="content">


            <form:form method="post" name="logonForm" modelAttribute="userForm" action="/admin/logon/">

                <c:if test="${environment.visible}">
                    <div class="form-group" style="position: absolute">
                        <span class="md-environment" style="<c:out value='${environment.cssStyle}'/>" data-environment-name="<c:out value='${environment.name}'/>" tabindex="0" aria-describedby="environment-description">
                            <c:if test="${not empty environment.icon}"><i class="ti <c:out value='${environment.icon}'/>" aria-hidden="true"></i></c:if>
                            <span><c:out value="${environment.name}"/></span>
                            <span id="environment-description" class="md-environment__tooltip" role="tooltip"><span><c:out value="${environment.description}"/></span></span>
                        </span>
                    </div>
                </c:if>

                <div class="form-group language-select">
                    <div class="custom-select">
                        <i class="ti ti-world" aria-hidden="true"></i>
                        <span class="selected-value"></span>
                        <form:select path="language" cssClass="lang select2 form-select" onchange="selectLanguage(this)" aria-label='<%=prop.getText("logon.language")%>'>
                            <form:option value="sk"><iwcm:text key="logon.language.slovak"/></form:option>
                            <form:option value="cz"><iwcm:text key="logon.language.czech"/></form:option>
                            <form:option value="en"><iwcm:text key="logon.language.english"/></form:option>
                        </form:select>
                    </div>
                </div>

                <div class="form-group logo">
                    <img src="/admin/v9/dist/images/logo-<%=brandSuffix%>.svg" alt="WebJET <%=brandSuffix.toUpperCase()%>" />
                </div>
                <div id="logon-form-wrapper">

                    <iwcm:present name="errors">
                        <div class="alert-wrapper">
                            <div role="alert" class="alert alert-danger">
                                <span>
                                    <iwcm:text key="user.form.errors"/>
                                </span>
                            </div>
                            <div role="alert" class="infotext">
                                <ul>
                                    <li>
                                        ${errors}
                                    </li>
                                </ul>
                            </div>
                        </div>
                    </iwcm:present>
                    <iwcm:present name="cancelChangePasswordAction">
                        <div role="alert" class="alert alert-success">
                            <span>
                                <iwcm:text key="logon.change_password.action_canceled"/>
                            </span>
                        </div>
                    </iwcm:present>
                    <iwcm:present name="changePasswordActionFailed">
                        <div role="alert" class="alert alert-danger">
                            <span>
                                <iwcm:text key="logon.password.invalid_parameters"/>
                            </span>
                        </div>
                    </iwcm:present>
                    <c:if test="${param.act eq 'changePasswordActionSuccess'}">
                        <div role="alert" class="alert alert-success">
                            <span>
                                <iwcm:text key="logon.password.change_successful"/>
                            </span>
                        </div>
                    </c:if>

                    <c:if test="${passwordResetRequested}">
                        <div role="alert" class="alert alert-success">
                            <span><iwcm:text key="logon.lost_password_send_success" param1=""/></span>
                        </div>
                    </c:if>

                    <c:if test="${autoRedirect == null}">
                        <div class="form-group">
                            <label class="control-label" for="username"><iwcm:text key="logon.usernameOrEmail"/></label>
                            <div class="input-icon">
                                <i class="ti ti-user" aria-hidden="true"></i>
                                <form:input path="username" id="username" maxlength="255" size="16" cssClass="form-control placeholder-no-fix" autocomplete="username"/>
                            </div>
                        </div>
                        <div class="form-group">
                            <label class="control-label" for="password"><iwcm:text key="user.password"/></label>
                            <div class="input-icon">
                                <i class="ti ti-lock" aria-hidden="true"></i>
                                <form:password path="password" id="password" maxlength="64" size="16" cssClass="form-control placeholder-no-fix" autocomplete="current-password" aria-describedby="password-strength-help"/>
                            </div>
                            <div class="password-strength-info" id="password-strength-help"></div>
                        </div>
                        <div class="form-group">
                            <button type="submit" name="login-submit" id="login-submit" class="btn btn-primary"><iwcm:text key="button.login"/><i class="ti ti-arrow-right" aria-hidden="true"></i></button>
                            <button type="button" class="btn btn-secondary btn-as-link lost-password pull-right" onclick="$('#sendPassword').show();$('#logon-form-wrapper').hide();document.getElementById('login-name').focus();"><iwcm:text key="logon.forgotYourPassword"/></button>
                        </div>
                    </c:if>
                    <c:if test="${isOAuth2Enabled}">
                        <c:forEach var="url" items="${logonUrls}">
                            <div class="form-group">
                                <button type="button" name="oauth2-login-submit" id="oauth2-login-submit" class="btn btn-primary" onclick="doOauthLogon('${url.value}')"><iwcm:text key="button.oauth2Login"/> ${url.key}<i class="ti ti-arrow-right" aria-hidden="true"></i></button>
                            </div>
                        </c:forEach>
                    </c:if>
                    <c:if test="${isPassKeyEnabled}">
                        <div id="passkey-error-wrapper" class="alert alert-danger" role="alert" style="display:none;">
                            <span></span>
                        </div>
                        <div id="passkey-info-wrapper" class="alert alert-info" role="status" style="display:none;">
                            <span><iwcm:text key="passkey.logon.info"/></span>
                        </div>
                        <div id="passkey-login-btn-wrapper" class="form-group" style="display:none;">
                            <button type="button" name="passkey-login-submit" id="passkey-login-submit" class="btn btn-primary" onclick="doPasskeyLogon()"><iwcm:text key="button.passkeyLogin"/><i class="ti ti-fingerprint" style="font-size: 20px;" aria-hidden="true"></i></button>
                        </div>
                    </c:if>
                </div>
            </form:form>

            <!-- LOGIN CONTENT Ende -->

            <!-- LOGIN ERROR Start -->

            <form name="f_lng" method="get" action="logon.jsp">
                <input type="hidden" name="language" value="" />
            </form>


            <div id="sendPassword" style="display: none;">
                <form id="sendPasswd" name="f_passwd" method="post" action="/admin/logon/">
                    <div class="form-group">
                        <label class="control-label" for="login-name"><iwcm:text key="logon.usernameOrEmail"/></label>
                        <div class="input-icon">
                            <i class="ti ti-user" aria-hidden="true"></i>
                            <input type="text" name="loginName" id="login-name" value="" class="form-control placeholder-no-fix" autocomplete="username" aria-describedby="login-name-help" />
                            <input type="text" name="language" value="${lng}" class="form-control" hidden/>
                        </div>
                        <div class="password-strength-info" id="login-name-help"><iwcm:text key="logon.recoverPassword.tooltip"/></div>
                    </div>
                    <div class="form-group">
                        <button type="submit" id="register-submit-btn" class="btn btn-primary"><iwcm:text key="logon.recoverPassword"/><i class="ti ti-arrow-right" aria-hidden="true"></i></button>
                        <button type="button" class="btn btn-secondary btn-as-link lost-password pull-right" onclick="$('#logon-form-wrapper').show();$('#sendPassword').hide();document.getElementById('username').focus();"><iwcm:text key="button.login"/></button></button>
                    </div>
                </form>
            </div>

        </div>
    </div>
</main>
<!-- LOGIN ERROR Ende -->


<!-- LOGIN ALL Ende -->

</body>

<iwcm:combine type="js" set="adminLogonJs" />

<script>
    setLoginName();

    function checkPassword(password) {
        let result = zxcvbnts.core.zxcvbn(password);
        return result;
    }

    var translations = [];

    translations["wj-password-strength.rating.js"]='<iwcm:text key="wj-password-strength.rating.js"/>';
    translations["wj-password-strength.rating.0.js"]='<iwcm:text key="wj-password-strength.rating.0.js"/>';
    translations["wj-password-strength.rating.1.js"]='<iwcm:text key="wj-password-strength.rating.1.js"/>';
    translations["wj-password-strength.rating.2.js"]='<iwcm:text key="wj-password-strength.rating.2.js"/>';
    translations["wj-password-strength.rating.3.js"]='<iwcm:text key="wj-password-strength.rating.3.js"/>';
    translations["wj-password-strength.rating.4.js"]='<iwcm:text key="wj-password-strength.rating.4.js"/>';

    translations["wj-password-strength.warnings.straightRow.js"] = '<iwcm:text key="wj-password-strength.warnings.straightRow.js"/>';
    translations["wj-password-strength.warnings.keyPattern.js"] = '<iwcm:text key="wj-password-strength.warnings.keyPattern.js"/>';
    translations["wj-password-strength.warnings.simpleRepeat.js"] = '<iwcm:text key="wj-password-strength.warnings.simpleRepeat.js"/>';
    translations["wj-password-strength.warnings.extendedRepeat.js"] = '<iwcm:text key="wj-password-strength.warnings.extendedRepeat.js"/>';
    translations["wj-password-strength.warnings.sequences.js"] = '<iwcm:text key="wj-password-strength.warnings.sequences.js"/>';
    translations["wj-password-strength.warnings.recentYears.js"] = '<iwcm:text key="wj-password-strength.warnings.recentYears.js"/>';
    translations["wj-password-strength.warnings.dates.js"] = '<iwcm:text key="wj-password-strength.warnings.dates.js"/>';
    translations["wj-password-strength.warnings.topTen.js"] = '<iwcm:text key="wj-password-strength.warnings.topTen.js"/>';
    translations["wj-password-strength.warnings.topHundred.js"] = '<iwcm:text key="wj-password-strength.warnings.topHundred.js"/>';
    translations["wj-password-strength.warnings.common.js"] = '<iwcm:text key="wj-password-strength.warnings.common.js"/>';
    translations["wj-password-strength.warnings.similarToCommon.js"] = '<iwcm:text key="wj-password-strength.warnings.similarToCommon.js"/>';
    translations["wj-password-strength.warnings.wordByItself.js"] = '<iwcm:text key="wj-password-strength.warnings.wordByItself.js"/>';
    translations["wj-password-strength.warnings.namesByThemselves.js"] = '<iwcm:text key="wj-password-strength.warnings.namesByThemselves.js"/>';
    translations["wj-password-strength.warnings.commonNames.js"] = '<iwcm:text key="wj-password-strength.warnings.commonNames.js"/>';
    translations["wj-password-strength.warnings.userInputs.js"] = '<iwcm:text key="wj-password-strength.warnings.userInputs.js"/>';

    function translate(key) {
        let translated = translations[key];
        if (typeof translated != undefined && translated != null) return translated;
        return key;
    }

    function bindPasswordStrength () {
        // all package will be available under zxcvbnts
        const options = {
          //translations: zxcvbnts['language-en'].translations,
          graphs: zxcvbnts['language-common'].adjacencyGraphs,
          dictionary: {
            ...zxcvbnts['language-common'].dictionary,
            ...zxcvbnts['language-en'].dictionary,
          },
        }
        zxcvbnts.core.zxcvbnOptions.setOptions(options)

        let $element = $("#password");
        let infoMessageDiv = $("div.password-strength-info");
        let timeout = null;
        $element.on("keyup", function(e) {
            clearTimeout(timeout);
            timeout = setTimeout(()=>{
                try {
                    let result = checkPassword($(this).val());
                    //console.log("Keydown, result=", result, " score=", result.score, "warning=", result.feedback.warning, "suggestions=", result.feedback.suggestions);
                    let feedback = result.feedback.warning;
                    if (feedback!=null && feedback != "") feedback = "<br/>" + translate("wj-password-strength.warnings."+feedback+".js");
                    else feedback = "";
                    let message = translate("wj-password-strength.rating.js") + " " + translate("wj-password-strength.rating."+result.score+".js") + " " + feedback;
                    infoMessageDiv.html(message);
                } catch (e) {}
            }, 100);
        });
    };

    jQuery(document).ready(function() {
        $(".md-environment").on("keydown", function(event) {
            if (event.key === "Escape") {
                this.setAttribute("data-tooltip-dismissed", "true");
                event.stopPropagation();
            }
        }).on("focus mouseenter", function() {
            this.removeAttribute("data-tooltip-dismissed");
        });

        try {
            bindPasswordStrength();
            $("#username").focus();
            checkPasskeyAvailability();
        } catch (e) {console.log(e);}

        //preserve hash
        if (window.location.hash!="") {
            var $form = $('#userForm');
            $form.attr('action', $form.attr('action') + window.location.hash);
        }
    });

    const customSelect = document.querySelector('.custom-select');
    const selectElement = customSelect.querySelector('select');
    const selectedValue = customSelect.querySelector('.selected-value');

    selectElement.addEventListener('change', function() {
        selectedValue.textContent = selectElement.options[selectElement.selectedIndex].text;
    });
    selectedValue.textContent = selectElement.options[selectElement.selectedIndex].text;



</script>


</html>
