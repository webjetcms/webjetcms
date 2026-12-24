package sk.iway.iwcm.stripes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import net.sourceforge.stripes.action.ActionBeanContext;
import net.sourceforge.stripes.action.StrictBinding;
import net.sourceforge.stripes.controller.StripesFilter;
import net.sourceforge.stripes.controller.StripesRequestWrapper;
import net.sourceforge.stripes.validation.ValidationErrors;
import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.SendMail;
import sk.iway.iwcm.SpamProtection;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.components.appuser.UserApp;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.captcha.Captcha;
import sk.iway.iwcm.system.datatable.annotations.DataTableColumn;
import sk.iway.iwcm.system.stripes.CSRF;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.users.AuthorizeAction;
import sk.iway.iwcm.users.UserDetails;
import sk.iway.iwcm.users.UserGroupDetails;
import sk.iway.iwcm.users.UserGroupsDB;
import sk.iway.iwcm.users.UsersDB;

class RegUserActionTest extends BaseWebjetTest {

    private static final String ALLOW_SAVE_OTHER_USER = "RegUserAction.ALLOW_SAVE_OTHER_USER";
    private final MockHttpServletRequest request = new MockHttpServletRequest(Constants.getServletContext());
    private final ActionBeanContext context = new ActionBeanContext();
    private final UserGroupsDB groups = mock(UserGroupsDB.class);

    static Stream<RegUserAction> actions() {
        return Stream.of(new RegUserAction(), new RegUserAjaxAction());
    }

    @Test
    void bindingMatchesEditorProfileAndCustomFormFields() throws Exception {
        var options = UserApp.class.getDeclaredField("show").getAnnotation(DataTableColumn.class).editor()[0].options();
        Set<String> fields = new HashSet<>();
        for (var option : options) {
            // Password confirmation is read directly from the request.
            if ("password2".equals(option.value())) continue;
            fields.add("userImage".equals(option.value()) ? "userImage" : "usr." + option.value());
        }
        fields.add("usr.oldPassword");
        // Custom registration forms may use aliases and a separate delivery address.
        fields.addAll(Set.of(
                "usr.emailAddress", "usr.PSC",
                "usr.deliveryFirstName", "usr.deliveryLastName", "usr.deliveryCompany", "usr.deliveryAdress",
                "usr.deliveryCity", "usr.deliveryPsc", "usr.deliveryCountry", "usr.deliveryPhone"));

        var binding = RegUserAction.class.getAnnotation(StrictBinding.class);
        assertNotNull(binding);
        assertEquals(StrictBinding.Policy.DENY, binding.defaultPolicy());
        assertEquals(fields, Set.of(binding.allow()));
    }

    @ParameterizedTest
    @MethodSource("actions")
    void customFormsBindAliasesAndSeparateDeliveryAddress(RegUserAction action) throws Exception {
        request.addParameter("usr.emailAddress", "Customer@Example.ORG");
        request.addParameter("usr.adress", "10 Main Street");
        request.addParameter("usr.PSC", "01234");
        request.addParameter("usr.deliveryFirstName", "Alice");
        request.addParameter("usr.deliveryLastName", "Smith");
        request.addParameter("usr.deliveryCompany", "Example Ltd");
        request.addParameter("usr.deliveryAdress", "20 River Road");
        request.addParameter("usr.deliveryCity", "London");
        request.addParameter("usr.deliveryPsc", "SW1A 1AA");
        request.addParameter("usr.deliveryCountry", "GB");
        request.addParameter("usr.deliveryPhone", "+44123456789");

        bind(action);

        UserDetails user = action.getUsr();
        assertEquals("customer@example.org", user.getEmail());
        assertEquals(user.getEmail(), user.getEmailAddress());
        assertEquals("10 Main Street", user.getAdress());
        assertEquals("01234", user.getZip());
        assertEquals(user.getZip(), user.getPSC());
        assertEquals("Alice", user.getDeliveryFirstName());
        assertEquals("Smith", user.getDeliveryLastName());
        assertEquals("Example Ltd", user.getDeliveryCompany());
        assertEquals("20 River Road", user.getDeliveryAdress());
        assertEquals("London", user.getDeliveryCity());
        assertEquals("SW1A 1AA", user.getDeliveryPsc());
        assertEquals("GB", user.getDeliveryCountry());
        assertEquals("+44123456789", user.getDeliveryPhone());
    }

    @ParameterizedTest
    @MethodSource("actions")
    void registrationOnlyBindsProfileFields(RegUserAction action) throws Exception {
        request.addParameter("usr.firstName", "Alice");
        request.addParameter("usr.email", "Alice@Example.ORG");
        request.addParameter("usr.zip", "01234");
        request.addParameter("usr.fieldE", "Profile value");
        request.addParameter("usr.admin", "true");
        request.addParameter("usr.authorized", "true");
        request.addParameter("usr.userId", "87");
        request.addParameter("usr.userGroupsIds", "12");
        request.addParameter("usr.editableGroups", "13");
        request.addParameter("usr.editablePages", "14");
        request.addParameter("usr.writableFolders", "/files/example/");
        request.addParameter("usr.fax", "21");
        request.addParameter("usr.position", "22");
        request.addParameter("usr.parentId", "23");
        request.addParameter("usr.photo", "/images/example.jpg");

        bind(action);

        UserDetails user = action.getUsr();
        assertEquals("Alice", user.getFirstName());
        assertEquals("alice@example.org", user.getEmail());
        assertEquals("01234", user.getPSC());
        assertEquals("Profile value", user.getFieldE());
        assertFalse(user.isAdmin());
        assertFalse(user.isAuthorized());
        assertEquals(-1, user.getUserId());
        assertEquals("", user.getUserGroupsIds());
        assertNull(user.getEditableGroups());
        assertNull(user.getEditablePages());
        assertNull(user.getWritableFolders());
        assertEquals("", user.getFaxId());
        assertEquals("", user.getPositionId());
        assertEquals(0, user.getParentId());
        assertEquals("", user.getPhoto());
    }

    @ParameterizedTest
    @MethodSource("actions")
    void profileKeepsStoredIdentityAndPermissions(RegUserAction action) throws Exception {
        UserDetails stored = new UserDetails();
        stored.setUserId(42);
        stored.setAdmin(true);
        stored.setUserGroupsIds("5,6");
        stored.setEditableGroups("7");
        stored.setEditablePages("8");
        stored.setWritableFolders("/files/profile/");

        request.addParameter("usr.oldPassword", "current");
        request.addParameter("usr.adress", "New address");
        request.addParameter(ALLOW_SAVE_OTHER_USER, "true");
        request.addParameter("usr.userId", "87");
        request.addParameter("usr.admin", "false");
        request.addParameter("usr.userGroupsIds", "12");
        request.addParameter("usr.editableGroups", "13");
        request.addParameter("usr.editablePages", "14");
        request.addParameter("usr.writableFolders", "/files/other/");

        bindProfile(action, stored);

        assertNull(request.getAttribute(ALLOW_SAVE_OTHER_USER));
        UserDetails user = action.getUsr();
        assertEquals("current", user.getOldPassword());
        assertEquals("New address", user.getAdress());
        assertEquals(42, user.getUserId());
        assertTrue(user.isAdmin());
        assertEquals("5,6", user.getUserGroupsIds());
        assertEquals("7", user.getEditableGroups());
        assertEquals("8", user.getEditablePages());
        assertEquals("/files/profile/", user.getWritableFolders());
    }

    @ParameterizedTest
    @MethodSource("actions")
    void teacherCanEditStudentWithSessionPermission(RegUserAction action) throws Exception {
        Identity teacher = mock(Identity.class);
        UserDetails student = new UserDetails();
        student.setUserId(87);
        request.addParameter("usr.firstName", "Alice");
        request.addParameter("usr.admin", "true");

        bindDelegatedEdit(action, teacher, student);

        assertSame(student, action.getUsr());
        assertEquals("true", request.getAttribute(ALLOW_SAVE_OTHER_USER));
        assertEquals("Alice", student.getFirstName());
        assertFalse(student.isAdmin());
        ValidationErrors errors = validateProfile(action);
        assertTrue(errors.isEmpty(), errors::toString);
        submit(action);
    }

    @ParameterizedTest
    @MethodSource("actions")
    void delegatedEditRejectsAdministratorEvenForAdminEditor(RegUserAction action) throws Exception {
        Identity editor = mock(Identity.class);
        when(editor.isAdmin()).thenReturn(true);
        when(editor.isEnabledItem("users.edit_admins")).thenReturn(true);
        UserDetails target = new UserDetails();
        target.setUserId(87);
        target.setAdmin(true);
        target.setFirstName("Original");
        request.addParameter("usr.firstName", "Changed");
        request.addParameter("usr.admin", "false");

        bindDelegatedEdit(action, editor, target);

        assertEquals("Original", target.getFirstName());
        assertTrue(target.isAdmin());
        assertInvalidTarget(action);
    }

    @Test
    void delegatedEditRejectsUnavailableUser() throws Exception {
        RegUserAction action = new RegUserAction();
        bindDelegatedEdit(action, mock(Identity.class), null);
        assertInvalidTarget(action);
    }

    @Test
    void ownAdminProfileStillRequiresOldPasswordWithSessionPermission() throws Exception {
        RegUserAction action = new RegUserAction();
        UserDetails admin = new UserDetails();
        admin.setUserId(42);
        admin.setAdmin(true);
        admin.setFirstName("Alice");
        request.getSession().setAttribute(ALLOW_SAVE_OTHER_USER, true);
        request.addParameter("usr.userId", "42");

        bindProfile(action, admin);

        assertNull(request.getAttribute(ALLOW_SAVE_OTHER_USER));
        assertTrue(action.getUsr().isAdmin());
        assertTrue(validateProfile(action).containsKey("user.oldPassword"));
    }

    @Test
    void missingProfileCannotTurnIntoRegistration() throws Exception {
        Identity editor = mock(Identity.class);
        when(editor.getUserId()).thenReturn(42);
        RegUserAction action = new RegUserAction();
        try (var users = mockStatic(UsersDB.class)) {
            users.when(() -> UsersDB.getCurrentUser(context)).thenReturn(editor);
            bind(action);
        }
        assertInvalidTarget(action);
    }

    @Test
    void profileOnlyChangesGroupsOfferedForSelfService() throws Exception {
        request.setAttribute("includePageParams", "groupIds=2,groupIdsEditable=3+4+5+6");
        request.addParameter("user_group_id", "3", "5", "7");
        request.addParameter("usr.admin", "true");
        request.addParameter("usr.authorized", "true");
        request.addParameter("usr.userGroupsIds", "7");
        group(2, true);
        group(3, true);
        group(4, true);
        group(5, false);
        group(6, false);
        group(7, true);
        RegUserAction action = new RegUserAction();
        UserDetails user = new UserDetails();
        user.setUserId(42);
        user.setUserGroupsIds("4,6,8");
        user.setAuthorized(false);
        bindProfile(action, user);

        submit(action);

        assertEquals(Set.of("2", "3", "6", "8"), Set.of(user.getUserGroupsIds().split(",")));
        assertFalse(user.isAdmin());
        assertFalse(user.isAuthorized());
    }

    @ParameterizedTest
    @CsvSource({
        "false, false, true,  saveSuccess_notlogged",
        "true,  false, false, auth_email_sent",
        "false, true,  false, user_auth_email_sent",
        "true,  true,  false, auth_email_sent"
    })
    void registrationAppliesApprovalRulesOnlyToConfiguredGroups(boolean approve, boolean verifyEmail,
            boolean authorized, String message) throws Exception {
        request.setAttribute("includePageParams", "groupIds=,groupIdsEditable=3,loginNewUser=false");
        request.addParameter("user_group_id", "3", "7");
        group(1, true);
        UserGroupDetails selected = group(3, true);
        selected.setRequireApprove(approve);
        selected.setRequireEmailVerification(verifyEmail);
        group(7, true).setRequireApprove(true);
        RegUserAction action = new RegUserAction();
        bind(action);

        try (var mail = mockStatic(RegUserAction.class); var welcome = mockStatic(AuthorizeAction.class)) {
            mail.when(() -> RegUserAction.sendNotAuthorizedInfoEmail(anyInt(), anyString(), any(DocDetails.class), any(), eq(RegUserAction.Verification.EMAIL_ONLY)))
                    .thenReturn(true);
            submit(action);
            if (approve) mail.verifyNoInteractions();
        }

        assertEquals("3", action.getUsr().getUserGroupsIds());
        assertEquals(authorized, action.getUsr().isAuthorized());
        assertEquals("components.user.newuser." + message, request.getAttribute("regUserMessageKey"));
    }

    @ParameterizedTest
    @CsvSource({"true, ''", "false, verification-token"})
    void customRegistrationEmailRespectsAdminApproval(boolean requireApprove, String expectedHash) throws Exception {
        request.setAttribute("includePageParams", "groupIds=3,requireEmailVerification=true,notAuthorizedEmailDocId=123");
        group(3, true).setRequireApprove(requireApprove);

        String body = submitCustomRegistrationEmail("Registration !LOGGED_USER_ID! hash=!AUTHORIZE_HASH!", true, !requireApprove);

        assertEquals("Registration 42 hash=" + expectedHash, body);
        assertEquals(requireApprove ? "components.user.newuser.auth_email_sent" : "components.user.newuser.user_auth_email_sent",
                request.getAttribute("regUserMessageKey"));
    }

    @Test
    void adminApprovalReplacesOnlyActivationLinks() throws Exception {
        request.setAttribute("includePageParams", "groupIds=3,notAuthorizedEmailDocId=123");
        group(3, true).setRequireApprove(true);
        String url = "/components/user/authorize.jsp?userId=!LOGGED_USER_ID!&hash=!AUTHORIZE_HASH!";
        String help = "<a href='/help'>Help</a>";

        String body = submitCustomRegistrationEmail(help + " <a href='" + url + "'>" + url + "</a>", true, false);

        assertEquals(help + " components.user.newuser.auth_email_sent", body);
    }

    @ParameterizedTest
    @CsvSource({
        "false, true,  user_auth_email_sent",
        "false, false, user_auth_email_NOTsent",
        "true,  true,  auth_email_sent"
    })
    void customTemplateWithoutLinkRespectsSelectedGroup(boolean requireApprove, boolean sent, String message) throws Exception {
        request.setAttribute("includePageParams", "groupIds=,groupIdsEditable=3,notAuthorizedEmailDocId=123");
        request.addParameter("user_group_id", "3");
        UserGroupDetails selected = group(3, true);
        selected.setRequireEmailVerification(true);
        selected.setRequireApprove(requireApprove);

        String body = submitCustomRegistrationEmail("Registration received", sent, !requireApprove);

        String expected = "Registration received";
        if (!requireApprove) {
            expected += "<br/><br/>Verify " + Tools.getBaseHref(context.getRequest())
                    + "/components/user/authorize.jsp?userId=42&hash=verification-token";
        }
        assertEquals(expected, body);
        assertEquals("components.user.newuser." + message, request.getAttribute("regUserMessageKey"));
    }

    private String submitCustomRegistrationEmail(String templateBody, boolean sent, boolean expectHash) throws Exception {
        request.addParameter("usr.email", "alice@example.org");
        RegUserAction action = new RegUserAction();
        bind(action);
        DocDetails template = new DocDetails();
        template.setData(templateBody);
        DocDB docDb = mock(DocDB.class);
        when(docDb.getDoc(123)).thenReturn(template);

        try (var props = mockMessages(); var users = mockStatic(UsersDB.class);
             var groupDb = mockStatic(UserGroupsDB.class); var audit = mockStatic(Adminlog.class);
             var docs = mockStatic(DocDB.class); var mail = mockStatic(SendMail.class)) {
            var prop = Prop.getInstance("sk");
            props.when(() -> Prop.getInstance(context.getRequest())).thenReturn(prop);
            when(prop.getText(eq("components.user.requireEmailVerification.body"), anyString(), anyString()))
                    .thenAnswer(invocation -> "Verify " + invocation.getArgument(2));
            groupDb.when(() -> UserGroupsDB.getInstance(true)).thenReturn(groups);
            users.when(() -> UsersDB.saveUser(action.getUsr())).thenAnswer(invocation -> {
                assertFalse(action.getUsr().isAuthorized());
                action.getUsr().setUserId(42);
                return true;
            });
            users.when(() -> UsersDB.getUser(42)).thenReturn(action.getUsr());
            users.when(() -> UsersDB.getGenerateAuthorizeHash(42)).thenReturn("verification-token");
            docs.when(DocDB::getInstance).thenReturn(docDb);
            mail.when(() -> SendMail.createAbsolutePath(anyString(), eq(context.getRequest())))
                    .thenAnswer(invocation -> invocation.getArgument(0));
            mail.when(() -> SendMail.send(any(), any(), eq("alice@example.org"), any(), anyString())).thenReturn(sent);

            action.bSubmit();

            assertFalse(action.getUsr().isAuthorized());
            users.verify(() -> UsersDB.getGenerateAuthorizeHash(anyInt()), times(expectHash ? 1 : 0));
            users.verify(() -> UsersDB.getGenerateAuthorizeHash(anyInt(), eq(true)), times(0));
            var body = ArgumentCaptor.forClass(String.class);
            mail.verify(() -> SendMail.send(any(), any(), eq("alice@example.org"), any(), body.capture()));
            return body.getValue();
        }
    }

    @ParameterizedTest
    @CsvSource({"true, false", "false, false", "true, true", "false, true"})
    void publicMailOverloadsOnlyReplaceExistingPlaceholders(boolean byId, boolean withLink) {
        UserDetails user = new UserDetails();
        user.setUserId(42);
        user.setEmail("alice@example.org");
        DocDetails template = new DocDetails();
        template.setData("Registration !LOGGED_USER_ID!" + (withLink ? " hash=!AUTHORIZE_HASH!" : ""));
        String expected = "Registration 42" + (withLink ? " hash=verification-token" : "");
        DocDB docDb = mock(DocDB.class);
        when(docDb.getDoc(123)).thenReturn(template);
        try (var users = mockStatic(UsersDB.class); var docs = mockStatic(DocDB.class); var mail = mockStatic(SendMail.class)) {
            users.when(() -> UsersDB.getUser(42)).thenReturn(user);
            users.when(() -> UsersDB.getGenerateAuthorizeHash(42)).thenReturn("verification-token");
            docs.when(DocDB::getInstance).thenReturn(docDb);
            mail.when(() -> SendMail.createAbsolutePath(anyString(), eq(request))).thenAnswer(invocation -> invocation.getArgument(0));
            mail.when(() -> SendMail.send(any(), any(), eq(user.getEmail()), any(), eq(expected))).thenReturn(true);

            if (byId) assertTrue(RegUserAction.sendNotAuthorizedInfoEmail(42, null, 123, request));
            else assertTrue(RegUserAction.sendNotAuthorizedInfoEmail(42, null, template, request));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"default", "custom with link", "custom without link"})
    void twoStepRegistrationNotifiesApproverOnlyOnFirstConfirmation(String templateType) throws Exception {
        boolean customTemplate = templateType.startsWith("custom");
        String adminEmail = "approvals@example.org";
        String userEmail = "eva@example.org";
        request.setAttribute("includePageParams", "groupIds=3,requireAuthorizationAfterVerification=true,infoemail="
                + adminEmail + (customTemplate ? ",notAuthorizedEmailDocId=123" : ""));
        request.addParameter("usr.email", userEmail);
        request.addParameter("usr.fieldE", "custom form value");
        group(3, true).setRequireApprove(true);
        RegUserAction action = new RegUserAction();
        bind(action);

        var confirmation = new MockHttpServletRequest(request.getServletContext());
        try (var pool = mockStatic(DBPool.class); var users = mockStatic(UsersDB.class);
             var props = mockMessages(); var groupDb = mockStatic(UserGroupsDB.class); var audit = mockStatic(Adminlog.class);
             var docs = mockStatic(DocDB.class); var mail = mockStatic(SendMail.class); var welcome = mockStatic(AuthorizeAction.class)) {
            Connection db = mock(Connection.class);
            PreparedStatement issueLink = mock(PreparedStatement.class);
            PreparedStatement findApprover = mock(PreparedStatement.class);
            pool.when(DBPool::getConnection).thenReturn(db);
            when(db.prepareStatement(contains("UPDATE users SET authorize_hash=?"))).thenReturn(issueLink);
            when(issueLink.executeUpdate()).thenReturn(1);
            when(db.prepareStatement(contains("SELECT user_id FROM users WHERE email=?"))).thenReturn(findApprover);
            when(findApprover.executeQuery()).thenReturn(mock(ResultSet.class));
            users.when(() -> UsersDB.getDomainIdSqlWhere(true)).thenReturn(" AND domain_id=7");
            users.when(() -> UsersDB.saveUser(action.getUsr())).thenAnswer(invocation -> {
                assertFalse(action.getUsr().isAuthorized());
                action.getUsr().setUserId(42);
                return true;
            });
            users.when(() -> UsersDB.getUser(42)).thenReturn(action.getUsr());
            users.when(() -> UsersDB.getGenerateAuthorizeHash(42, true)).thenCallRealMethod();
            groupDb.when(() -> UserGroupsDB.getInstance(true)).thenReturn(groups);
            groupDb.when(UserGroupsDB::getInstance).thenReturn(groups);

            var prop = Prop.getInstance("sk");
            props.when(() -> Prop.getInstance(confirmation)).thenReturn(prop);
            props.when(() -> Prop.getInstance(context.getRequest())).thenReturn(prop);
            when(prop.getText(eq("components.user.requireEmailVerification.bodyBeforeApproval"), anyString(), anyString()))
                    .thenAnswer(invocation -> invocation.getArgument(2));
            if (customTemplate) {
                DocDetails template = new DocDetails();
                template.setData("custom with link".equals(templateType) ? "hash=!AUTHORIZE_HASH!" : "Registration received");
                DocDB docDb = mock(DocDB.class);
                when(docDb.getDoc(123)).thenReturn(template);
                docs.when(DocDB::getInstance).thenReturn(docDb);
            }
            mail.when(() -> SendMail.createAbsolutePath(anyString(), eq(context.getRequest())))
                    .thenAnswer(invocation -> invocation.getArgument(0));
            mail.when(() -> SendMail.send(any(), any(), eq(userEmail), any(), anyString())).thenReturn(true);
            action.bSubmit();

            assertEquals("components.user.newuser.user_auth_email_sent", request.getAttribute("regUserMessageKey"));
            var body = ArgumentCaptor.forClass(String.class);
            mail.verify(() -> SendMail.send(any(), any(), eq(userEmail), any(), body.capture()));
            mail.verify(() -> SendMail.send(any(), any(), eq(adminEmail), any(), any()), times(0));
            String hash = body.getValue().split("hash=", 2)[1];
            assertTrue(hash.startsWith(UsersDB.ADMIN_APPROVAL_HASH_PREFIX));
            verify(issueLink).setString(1, hash);
            verify(issueLink).setInt(2, 42);
            String approvalField = RegUserAction.REQUIRE_AUTHORIZATION_AFTER_VERIFICATION + "-" + adminEmail;
            users.when(() -> UsersDB.consumeAdminApprovalHash(42, hash, approvalField)).thenReturn(true, false);
            assertEquals("user.authorize.fail", RegUserAction.confirmRegistrationEmail(42, "unused", confirmation));
            assertEquals("user.authorize.success.waitingForAdmin", RegUserAction.confirmRegistrationEmail(42, hash, confirmation));
            assertEquals("user.authorize.fail", RegUserAction.confirmRegistrationEmail(42, hash, confirmation));
            mail.verify(() -> SendMail.send(any(), any(), eq(adminEmail), any(), contains("reguser.need_approve")));
            mail.verify(() -> SendMail.send(any(), any(), eq(adminEmail), any(), any()), times(1));
            welcome.verifyNoInteractions();
            assertFalse(action.getUsr().isAuthorized());
        }
    }

    @Test
    void profileEditPreservesPendingApprover() throws Exception {
        String approvalField = RegUserAction.REQUIRE_AUTHORIZATION_AFTER_VERIFICATION + "-admin@example.org";
        UserDetails pending = new UserDetails();
        pending.setUserId(87);
        pending.setFieldE(approvalField);
        request.addParameter("usr.fieldE", "ordinary profile value");
        RegUserAction action = new RegUserAction();
        bindDelegatedEdit(action, mock(Identity.class), pending);

        submit(action);

        assertEquals(approvalField, pending.getFieldE());
    }

    @Test
    void twoStepRegistrationRequiresAConfiguredOrLocalApprovalMailbox() throws Exception {
        request.setAttribute("includePageParams", "groupIds=,requireAuthorizationAfterVerification=true");
        RegUserAction action = new RegUserAction();
        bind(action);
        try (var props = mockMessages(); var users = mockStatic(UsersDB.class); var pool = mockStatic(DBPool.class);
             var mail = mockStatic(SendMail.class)) {
            Connection db = mock(Connection.class);
            PreparedStatement lookup = mock(PreparedStatement.class);
            pool.when(DBPool::getConnection).thenReturn(db);
            when(db.prepareStatement(anyString())).thenReturn(lookup);
            when(lookup.executeQuery()).thenReturn(mock(ResultSet.class));
            action.bSubmit();

            assertNotNull(request.getAttribute("errorText"));
            users.verify(() -> UsersDB.saveUser(any()), times(0));
            mail.verifyNoInteractions();
        }
    }

    @ParameterizedTest
    @CsvSource({
        "requireAuthorizationAfterVerification=true, 0",
        "'requireAuthorizationAfterVerification=true,infoemail=invalid', 0",
        "'', 1"
    })
    void ajaxReportsMissingApprovalMailboxOrFailedSave(String options, int expectedSaveCalls) throws Exception {
        String body = submitAjaxRegistration(options, "alice@example.org", false, expectedSaveCalls);

        assertTrue(body.contains("ok:false"));
        assertTrue(body.contains("errorResult:\"stripes.ajax.errors.header"));
        assertTrue(body.contains("components.user.newuser.errorSavingUser"));
        assertTrue(context.getValidationErrors().containsKey(ValidationErrors.GLOBAL_ERROR));
        assertNull(request.getAttribute("RegUserActionsaveOK"));
    }

    @Test
    void ajaxPreservesFieldValidationErrors() throws Exception {
        String body = submitAjaxRegistration("", "invalid", false, 0);

        assertTrue(body.contains("ok:false"));
        assertTrue(body.contains("userForm.err.email"));
        assertTrue(context.getValidationErrors().containsKey("user.email"));
        assertFalse(context.getValidationErrors().containsKey(ValidationErrors.GLOBAL_ERROR));
    }

    @Test
    void ajaxReportsSuccessfulRegistration() throws Exception {
        String body = submitAjaxRegistration("", "alice@example.org", true, 1);

        assertTrue(body.contains("ok:true"));
        assertTrue(body.contains("userId:42"));
        assertTrue(body.contains("errorResult:null"));
        assertTrue(body.contains("components.user.newuser.saveSuccess_notlogged"));
    }

    private String submitAjaxRegistration(String options, String email, boolean saveSucceeds, int expectedSaveCalls) throws Exception {
        request.setAttribute("includePageParams", "groupIds=,required=login+email,loginNewUser=false,useAjax=true," + options);
        request.addParameter("usr.login", "alice");
        request.addParameter("usr.email", email);
        RegUserAjaxAction action = new RegUserAjaxAction();
        bind(action);

        try (var props = mockMessages(); var users = mockStatic(UsersDB.class); var pool = mockStatic(DBPool.class);
             var spam = mockStatic(SpamProtection.class); var captcha = mockStatic(Captcha.class);
             var groupDb = mockStatic(UserGroupsDB.class); var audit = mockStatic(Adminlog.class);
             var welcome = mockStatic(AuthorizeAction.class); var mail = mockStatic(SendMail.class);
             var csrf = mockStatic(CSRF.class)) {
            spam.when(() -> SpamProtection.canPost("userform", null, context.getRequest())).thenReturn(true);
            captcha.when(() -> Captcha.validateResponse(context.getRequest(), null, "userform")).thenReturn(true);
            Connection db = mock(Connection.class);
            PreparedStatement lookup = mock(PreparedStatement.class);
            pool.when(DBPool::getConnection).thenReturn(db);
            when(db.prepareStatement(anyString())).thenReturn(lookup);
            when(lookup.executeQuery()).thenReturn(mock(ResultSet.class));
            groupDb.when(() -> UserGroupsDB.getInstance(true)).thenReturn(groups);
            users.when(() -> UsersDB.saveUser(action.getUsr())).thenAnswer(invocation -> {
                if (saveSucceeds) action.getUsr().setUserId(42);
                return saveSucceeds;
            });

            var errors = context.getValidationErrors();
            action.validation(errors);
            var resolution = errors.isEmpty() ? action.bSubmit() : action.handleValidationErrors(errors);
            var response = new MockHttpServletResponse();
            resolution.execute(context.getRequest(), response);

            users.verify(() -> UsersDB.saveUser(any()), times(expectedSaveCalls));
            if (!saveSucceeds) {
                welcome.verifyNoInteractions();
                mail.verifyNoInteractions();
            }
            return response.getContentAsString();
        }
    }

    private void bindDelegatedEdit(RegUserAction action, Identity editor, UserDetails target) throws Exception {
        when(editor.getUserId()).thenReturn(42);
        request.getSession().setAttribute(ALLOW_SAVE_OTHER_USER, true);
        request.addParameter("usr.userId", "87");
        try (var users = mockStatic(UsersDB.class)) {
            users.when(() -> UsersDB.getCurrentUser(context)).thenReturn(editor);
            users.when(() -> UsersDB.getUser(87)).thenReturn(target);
            bind(action);
            users.verify(() -> UsersDB.getUser(87));
        }
    }

    private static MockedStatic<Prop> mockMessages() {
        Prop prop = mock(Prop.class);
        when(prop.getText(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        when(prop.getText(anyString(), eq(false))).thenAnswer(invocation -> invocation.getArgument(0));
        var props = mockStatic(Prop.class);
        props.when(() -> Prop.getInstance(anyString())).thenReturn(prop);
        return props;
    }

    private ValidationErrors validateProfile(RegUserAction action) throws Exception {
        request.setAttribute("includePageParams", "groupIds=,required=firstName");
        try (var props = mockMessages(); var spam = mockStatic(SpamProtection.class);
             var captcha = mockStatic(Captcha.class); var pool = mockStatic(DBPool.class);
             var queries = mockConstruction(SimpleQuery.class)) {
            spam.when(() -> SpamProtection.canPost("userform", null, context.getRequest())).thenReturn(true);
            captcha.when(() -> Captcha.validateResponse(context.getRequest(), null, "userform")).thenReturn(true);
            Connection connection = mock(Connection.class);
            PreparedStatement statement = mock(PreparedStatement.class);
            pool.when(DBPool::getConnection).thenReturn(connection);
            when(connection.prepareStatement(anyString())).thenReturn(statement);
            when(statement.executeQuery()).thenReturn(mock(ResultSet.class));
            ValidationErrors errors = new ValidationErrors();
            action.validation(errors);
            return errors;
        }
    }

    private void assertInvalidTarget(RegUserAction action) {
        assertNull(request.getAttribute(ALLOW_SAVE_OTHER_USER));
        try (var props = mockMessages(); var users = mockStatic(UsersDB.class)) {
            ValidationErrors errors = new ValidationErrors();
            action.validation(errors);
            assertTrue(errors.containsKey(ValidationErrors.GLOBAL_ERROR));
            action.bSubmit();
            users.verifyNoInteractions();
        }
    }

    private UserGroupDetails group(int id, boolean editable) {
        UserGroupDetails group = new UserGroupDetails();
        group.setUserGroupId(id);
        group.setAllowUserEdit(editable);
        group.setRequireApprove(false);
        when(groups.getUserGroup(id)).thenReturn(group);
        return group;
    }

    private void submit(RegUserAction action) {
        try (var props = mockMessages(); var users = mockStatic(UsersDB.class);
             var groupDb = mockStatic(UserGroupsDB.class); var audit = mockStatic(Adminlog.class)) {
            groupDb.when(() -> UserGroupsDB.getInstance(true)).thenReturn(groups);
            users.when(() -> UsersDB.saveUser(action.getUsr())).thenReturn(true);
            action.bSubmit();
            users.verify(() -> UsersDB.saveUser(action.getUsr()));
        }
    }

    private void bindProfile(RegUserAction action, UserDetails stored) throws Exception {
        Identity loggedUser = mock(Identity.class);
        when(loggedUser.getUserId()).thenReturn(stored.getUserId());
        try (var users = mockStatic(UsersDB.class)) {
            users.when(() -> UsersDB.getCurrentUser(context)).thenReturn(loggedUser);
            users.when(() -> UsersDB.getUser(stored.getUserId())).thenReturn(stored);
            bind(action);
        }
        assertSame(stored, action.getUsr());
    }

    private void bind(RegUserAction action) throws Exception {
        request.setAttribute("path_filter_orig_path", "/profile/");
        context.setServletContext(request.getServletContext());
        context.setRequest(new StripesRequestWrapper(request) {
            @Override
            public Locale getLocale() {
                return request.getLocale();
            }
        });
        context.setEventName("bSubmit");
        action.setContext(context);
        var errors = StripesFilter.getConfiguration().getActionBeanPropertyBinder().bind(action, context, true);
        assertTrue(errors.isEmpty(), errors::toString);
    }
}
