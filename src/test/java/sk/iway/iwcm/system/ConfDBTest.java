package sk.iway.iwcm.system;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.DBPool;
import sk.iway.iwcm.PathFilter;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.common.DocTools;
import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.tags.WriteTag;

class ConfDBTest {

    private static final List<String> CONSOLIDATED_DEFAULT_NAMES = List.of(
            "defaultSkin",
            "auditJpaDisabledEntities",
            "mariaDbDefaultEngine",
            "sk.iway.iwcm.qa.AddAction.sendAdminMail.url",
            "xsrfParamNameExceptionSystem",
            "componentsDirectCallExceptionsSystem",
            "insertScriptCacheMinutes",
            "xssHtmlAllowedFieldsSystem");

    private static final String XSRF_PARAM_NAME_EXCEPTION_SYSTEM =
            "docid,historyid,_logLevel,combineEnabled,combineEnabledRequest,groupid,forward,forceBrowserDetector,_writePerfStat,_disableCache,printTrace,isPopup,isDmail,NO_WJTOOLBAR,userlngr,page,words,datumOd,datumDo,btnSubmit,search,language,__lng,lng,userid,userId,webjetDmsp,formId,hash,invoiceId,auth,loginName,t,f,v,forum,NO_WJTOOLBAR,isPdfVersion,fbclid,utm_source,utm_medium,utm_campaign,utm_term,utm_content,formName,showTextKeys,extURL,id,removePerm,showBanner"
            + ",tempId,redirectId,dir,bid,actualDir,pId,origUrl,week,w,h,ip,c,noip,rnd,login,auth,reservationDate,iID,name,act,datum,basketAct,invoicePaymentId,email,save,scheduleId,rootDir,securityEvent,deviceConfirmation";

    @BeforeEach
    void initializeConfigurationCatalog() {
        Constants.clearValues();
        ConstantsV9.clearValuesWebJet9();
    }

    @AfterEach
    void restoreConfigurationCatalog() {
        Constants.clearValues();
        ConstantsV9.clearValuesWebJet9();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("modernDefaults")
    void modernDefaultIsCurrentAndCatalogued(String name, String expectedValue) {
        Constants.clearValues();

        List<ConfDetails> catalogEntries = Constants.getAllValues().stream()
                .filter(conf -> name.equals(conf.getName()))
                .toList();

        assertTrue(Constants.containsKey(name));
        assertEquals(expectedValue, Constants.getString(name));
        assertEquals(1, catalogEntries.size());
        assertEquals(expectedValue, catalogEntries.get(0).getValue());
    }

    /** Direct calls require exact paths and the retired Q&A and calendar links have no exceptions. */
    @Test
    void directCallDefaultsUseExactPathsAndExcludeRetiredLinks() {
        for (String rule : Constants.getArray("componentsDirectCallExceptionsSystem")) {
            assertTrue(rule.startsWith("/") && rule.endsWith("!"), rule);
        }

        String exceptions = "componentsDirectCallExceptions";
        String question = "/components/qa/admin_answer.jsp";
        assertFalse(DocTools.isXssStrictUrlException(question, exceptions));
        assertFalse(DocTools.isXssStrictUrlException("/components/cloud/calendar/potvrd_akciu_verejnost.jsp", exceptions));
        assertFalse(DocTools.isXssStrictUrlException(question, "xsrfUrlException"));
    }

    @Test
    void directComponentCallsMatchThePublicReservationAndForumEntryPoints() {
        String exceptions = "componentsDirectCallExceptions";
        for (String page : List.of("addReservation.jsp", "reservation_getimage.jsp",
                "reservation_list.jsp", "reservation-ajax_utf-8.jsp", "get_reservation_objects_ajax.jsp")) {
            assertTrue(DocTools.isXssStrictUrlException("/components/reservation/" + page, exceptions), page);
        }
        for (String page : List.of("room_list.jsp", "reservation_object_reservation_form.jsp",
                "email_reservation.jsp", "email_reservation_detail.jsp", "addReservation.jsp.other.jsp")) {
            assertFalse(DocTools.isXssStrictUrlException("/components/reservation/" + page, exceptions), page);
        }
        assertTrue(DocTools.isXssStrictUrlException("/components/forum/forum_mb.jsp", exceptions));
        assertTrue(DocTools.isXssStrictUrlException("/components/forum/forum_mb_open.jsp", exceptions));
        assertFalse(DocTools.isXssStrictUrlException("/components/forum/forum_mb_view_user_profile.jsp", exceptions));
        assertTrue(DocTools.isXssStrictUrlException("/components/user/change_password.jsp", exceptions));
    }

    /** The default direct-call exception covers only the basket script at its standard path. */
    @Test
    void directScriptCallsRequireTheExactBasketPath() {
        String exceptions = "componentsDirectCallExceptions";
        assertTrue(DocTools.isXssStrictUrlException("/components/basket/jscript.jsp", exceptions));
        assertFalse(DocTools.isXssStrictUrlException("/components/basket/jscript.jsp.other.jsp", exceptions));
        assertFalse(DocTools.isXssStrictUrlException("/components/example/jscript.jsp", exceptions));
        assertFalse(DocTools.isXssStrictUrlException("/components/example/jscripts.jsp", exceptions));
    }

    /** Each public script has its own exact rule. */
    @Test
    void directScriptCallsUseExactPathsForPublicJavaScriptJsps() {
        String exceptions = "componentsDirectCallExceptions";
        List<String> rules = List.of(Constants.getArray("componentsDirectCallExceptionsSystem"));
        for (String script : List.of("page_functions.js.jsp", "ajax_form_send.js.jsp", "password_strenght.js.jsp")) {
            String path = "/components/_common/javascript/" + script;
            assertTrue(rules.contains(path + "!"), path);
            assertTrue(DocTools.isXssStrictUrlException(path, exceptions), path);
        }
        for (String script : List.of("_common/cleditor/jquery.cleditor.js.jsp", "_common/javascript/jquery.jeditable.js.jsp",
                "grideditor/cloud.grideditor.js.jsp", "grideditor/editor.grideditor.js.jsp",
                "inquiry/inquiry_functions.js.jsp", "example/page_functions.js.jsp")) {
            assertFalse(DocTools.isXssStrictUrlException("/components/" + script, exceptions), script);
        }
    }

    /** Direct AJAX calls require an exact entry for the component's JSP. */
    @Test
    void directAjaxCallsRequireExactComponentPaths() {
        String exceptions = "componentsDirectCallExceptions";
        List<String> rules = List.of(Constants.getArray("componentsDirectCallExceptionsSystem"));
        assertFalse(rules.contains("%ajax"));
        for (String page : List.of("basket/basket_ajax.jsp", "form/catpcha_ajax.jsp",
                "form/re_captcha_ajax.jsp", "form/set_re_catpcha_ajax.jsp", "gallery/ajax/getimagedata.jsp",
                "gdpr/cookie_bar_ajax.jsp", "gdpr/cookie_save_ajax.jsp", "grideditor/phantom/phantom_sablona_ajax.jsp",
                "inquiry/ajax_vote.jsp", "news-calendar/news_calendar-ajax_utf-8.jsp", "rating/ajax-star-rating.jsp",
                "reservation/get_reservation_objects_ajax.jsp", "reservation/reservation-ajax_utf-8.jsp",
                "stat/stat_async_ajax.jsp")) {
            String path = "/components/" + page;
            assertTrue(rules.contains(path + "!"), path);
            assertTrue(DocTools.isXssStrictUrlException(path, exceptions), path);
        }
        for (String page : List.of("example/basket_ajax.jsp", "gallery/ajax/other.jsp",
                "form/re_captcha_ajax.jsp.other.jsp", "form/invisible_captcha_ajax.jsp", "news/ajax_docstable.jsp")) {
            assertFalse(DocTools.isXssStrictUrlException("/components/" + page, exceptions), page);
        }
    }

    /** The JSON feed exception is limited to the standard news JSP. */
    @Test
    void directJsonCallsRequireTheExactNewsPath() {
        String exceptions = "componentsDirectCallExceptions";
        assertTrue(DocTools.isXssStrictUrlException("/components/news/news-json.jsp", exceptions));
        for (String page : List.of("export/json.jsp", "json_editor/editor.jsp", "json_editor/listing.jsp",
                "example/news-json.jsp", "news/news-json.jsp.other.jsp")) {
            assertFalse(DocTools.isXssStrictUrlException("/components/" + page, exceptions), page);
        }
    }

    /** Direct calls match the standard JSP paths, excluding retired components. */
    @Test
    void directComponentCallsMatchStandardPathsAndExcludeRetiredPages() {
        String exceptions = "componentsDirectCallExceptions";
        for (String page : List.of("_common/wysiwyg/empty.jsp", "_common/wysiwyg/wysiwyg.jsp",
                "iframe_blank.jsp", "iframe_blank_transparent.jsp", "_common/combine.jsp", "forum/new.jsp")) {
            assertTrue(DocTools.isXssStrictUrlException("/components/" + page, exceptions), page);
        }
        for (String page : List.of("_common/wysiwyg/other.jsp", "iframe_blank_other.jsp",
                "_common/combine.jsp.other.jsp", "example/new.jsp", "adresar/detail.jsp", "gallery/send_card.jsp")) {
            assertFalse(DocTools.isXssStrictUrlException("/components/" + page, exceptions), page);
        }
    }

    /** Personalized JSPs, including installation-specific copies, bypass the component output cache. */
    @Test
    void excludesPersonalizedJspPathsFromCacheByDefault() {
        assertTrue(WriteTag.isComponentCacheExcluded("/components/reservation/reservation_list.jsp"));
        assertTrue(WriteTag.isComponentCacheExcluded("/components/forum/forum_mb.jsp"));
        assertTrue(WriteTag.isComponentCacheExcluded("/components/user/forget_password.jsp"));
        assertTrue(WriteTag.isComponentCacheExcluded("/components/customer/user/forget_password.jsp"));
        assertFalse(WriteTag.isComponentCacheExcluded("/components/forum/forum.jsp"));
    }

    @Test
    void constantsV9DoesNotOverrideDefaultsConsolidatedInConstants() {
        Constants.clearValues();
        List<String> valuesBeforeV9Initialization = CONSOLIDATED_DEFAULT_NAMES.stream()
                .map(Constants::getString)
                .toList();

        assertEquals("60", Constants.getString("insertScriptCacheMinutes"));

        String directCallExceptions = Constants.getString("componentsDirectCallExceptionsSystem");
        for (String legacyException : List.of(
                "/components/cestovka/",
                "/components/magzilla/",
                "/components/helpdesk/",
                "/components/mail/",
                "/components/mcalendar/",
                "/components/chat/js.jsp",
                "/components/user/logon.jsp")) {
            assertFalse(directCallExceptions.contains(legacyException));
        }

        assertTrue(Stream.of(Constants.getString("xssHtmlAllowedFieldsSystem").split(","))
                .anyMatch("question_text"::equals));

        ConstantsV9.clearValuesWebJet9();

        for (int i = 0; i < CONSOLIDATED_DEFAULT_NAMES.size(); i++) {
            String name = CONSOLIDATED_DEFAULT_NAMES.get(i);
            assertEquals(valuesBeforeV9Initialization.get(i), Constants.getString(name));
            List<ConfDetails> catalogEntries = Constants.getAllValues().stream()
                    .filter(conf -> name.equals(conf.getName()))
                    .toList();
            assertEquals(1, catalogEntries.size());
            assertEquals(Constants.getString(name), catalogEntries.get(0).getValue());
        }
    }

    /** Only two unencrypted stored values may appear together in the configuration audit. */
    @ParameterizedTest
    @CsvSource({
            "encrypted:old, AAA, AAA",
            "previous, encrypted:new, encrypted:new",
            "encrypted:old, encrypted:new, encrypted:new",
            "previous, updated, previous -> updated",
            "'', updated, updated",
            ", first, first"
    })
    void setNameAuditsConfigurationChange(String storedValue, String newValue, String expectedValues) throws Exception {
        PreparedStatement select = mock(PreparedStatement.class);
        ResultSet row = mock(ResultSet.class);
        when(select.executeQuery()).thenReturn(row);
        when(row.next()).thenReturn(storedValue != null);
        when(row.getString("value")).thenReturn(storedValue);

        assertConfigurationAudit(select, storedValue != null, newValue, expectedValues);
    }

    /** An unavailable stored value cannot be replaced with a potentially decrypted runtime value. */
    @Test
    void setNameOmitsPreviousValueWhenAuditReadFails() throws Exception {
        PreparedStatement select = mock(PreparedStatement.class);
        when(select.executeQuery()).thenThrow(new SQLException("Read failed"));

        assertConfigurationAudit(select, true, "updated", "updated");
    }

    private void assertConfigurationAudit(PreparedStatement select, boolean existingRow, String newValue, String expectedValues) throws Exception {
        String name = "configurationAuditTest";
        Constants.setString(name, "decrypted-runtime-value");
        RequestBean request = new RequestBean();
        request.setUserId(1);
        Connection connection = mock(Connection.class);
        String table = ConfDB.CONF_TABLE_NAME;
        PreparedStatement update = mock(PreparedStatement.class);
        when(connection.prepareStatement("SELECT value FROM " + table + " WHERE name=?")).thenReturn(select);
        when(connection.prepareStatement("UPDATE " + table + " SET value=?, date_changed=? WHERE name=?")).thenReturn(update);
        when(update.executeUpdate()).thenReturn(existingRow ? 1 : 0);
        when(connection.prepareStatement("INSERT INTO " + table + " (name, value, date_changed) VALUES (?,?,?)")).thenReturn(mock(PreparedStatement.class));

        try (var context = mockStatic(SetCharacterEncodingFilter.class);
                var dbPool = mockStatic(DBPool.class);
                var adminlog = mockStatic(Adminlog.class)) {
            context.when(SetCharacterEncodingFilter::getCurrentRequestBean).thenReturn(request);
            dbPool.when(DBPool::getConnection).thenReturn(connection);

            assertTrue(ConfDB.setName(name, newValue));
            adminlog.verify(() -> Adminlog.add(Adminlog.TYPE_CONF_UPDATE,
                    "Nastavena konfiguracna premenna: " + name + "\n" + expectedValues, -1, -1));
        }

        if (newValue.startsWith("encrypted:")) verify(select, never()).executeQuery();
        else verify(select).setString(1, name);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("consolidatedDefaultNames")
    void deleteNameRestoresModernDefault(String name) throws Exception {
        Constants.clearValues();
        String expectedValue = Constants.getString(name);
        String deleteSql = "DELETE FROM " + ConfDB.CONF_TABLE_NAME + " WHERE name=?";
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        when(connection.prepareStatement(deleteSql)).thenReturn(statement);
        Constants.setString(name, "custom-value");

        try (MockedStatic<DBPool> dbPool = mockStatic(DBPool.class);
                MockedStatic<Adminlog> adminlog = mockStatic(Adminlog.class)) {
            dbPool.when(DBPool::getConnection).thenReturn(connection);

            assertTrue(ConfDB.deleteName(name));

            assertTrue(Constants.containsKey(name));
            assertEquals(expectedValue, Constants.getString(name));
        }

        verify(connection).prepareStatement(deleteSql);
        verify(statement).setString(1, name);
        verify(statement).execute();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("consolidatedDefaultNames")
    void refreshVariableRestoresModernDefaultAfterRemoteDelete(String name) {
        Constants.clearValues();
        String expectedValue = Constants.getString(name);
        String valueSql = "SELECT value FROM " + ConfDB.CONF_TABLE_NAME + " WHERE name=?";
        String countSql = "SELECT COUNT(*) FROM " + ConfDB.CONF_TABLE_NAME + " WHERE name=?";
        Constants.setString(name, "custom-value");

        try (MockedConstruction<SimpleQuery> queries = mockConstruction(SimpleQuery.class, (query, context) -> {
            when(query.forString(valueSql, name)).thenReturn(null);
            when(query.forInt(countSql, name)).thenReturn(0);
        })) {
            ConfDB.refreshVariable(name);

            assertEquals(2, queries.constructed().size());
            verify(queries.constructed().get(0)).forString(valueSql, name);
            verify(queries.constructed().get(1)).forInt(countSql, name);
            assertTrue(Constants.containsKey(name));
            assertEquals(expectedValue, Constants.getString(name));
        }
    }

    @Test
    void setRuntimeValueAppliesSpecialLinkTypeRepresentation() {
        assertEquals(String.valueOf(Constants.LINK_TYPE_HTML), ConfDB.normalizeRuntimeValue("linkType", "html"));
        assertEquals(String.valueOf(Constants.LINK_TYPE_DOCID), ConfDB.normalizeRuntimeValue("linkType", "docid"));
        assertEquals(String.valueOf(Constants.LINK_TYPE_HTML), ConfDB.normalizeRuntimeValue("linkType", String.valueOf(Constants.LINK_TYPE_HTML)));
        assertEquals(String.valueOf(Constants.LINK_TYPE_DOCID), ConfDB.normalizeRuntimeValue("linkType", String.valueOf(Constants.LINK_TYPE_DOCID)));

        try (MockedStatic<Constants> constants = mockStatic(Constants.class)) {
            ConfDB.setRuntimeValue("linkType", "html");
            ConfDB.setRuntimeValue("linkType", "docid");

            constants.verify(() -> Constants.setInt("linkType", Constants.LINK_TYPE_HTML));
            constants.verify(() -> Constants.setInt("linkType", Constants.LINK_TYPE_DOCID));
        }
    }

    @Test
    void deleteNameRestoresDefaultThroughRuntimeSideEffects() throws Exception {
        String name = "pathFilterBlockedPaths";
        String defaultValue = ConfDB.getOldValue(name);
        String deleteSql = "DELETE FROM " + ConfDB.CONF_TABLE_NAME + " WHERE name=?";
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        when(connection.prepareStatement(deleteSql)).thenReturn(statement);
        Constants.setString(name, "custom-blocked-path");

        try (MockedStatic<DBPool> dbPool = mockStatic(DBPool.class);
                MockedStatic<Adminlog> adminlog = mockStatic(Adminlog.class);
                MockedStatic<PathFilter> pathFilter = mockStatic(PathFilter.class)) {
            dbPool.when(DBPool::getConnection).thenReturn(connection);

            assertTrue(ConfDB.deleteName(name));

            pathFilter.verify(PathFilter::resetBlockedPaths);
            assertEquals(defaultValue, Constants.getString(name));
        }

        verify(connection).prepareStatement(deleteSql);
        verify(statement).setString(1, name);
        verify(statement).execute();
    }

    @Test
    void deleteNameRemovesRuntimeValueWithoutDefault() throws Exception {
        String name = "configurationDatabaseOnlyResetTest";
        String deleteSql = "DELETE FROM " + ConfDB.CONF_TABLE_NAME + " WHERE name=?";
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        when(connection.prepareStatement(deleteSql)).thenReturn(statement);
        Constants.setString(name, "database-only-value");
        assertTrue(Constants.containsKey(name));

        try (MockedStatic<DBPool> dbPool = mockStatic(DBPool.class);
                MockedStatic<Adminlog> adminlog = mockStatic(Adminlog.class)) {
            dbPool.when(DBPool::getConnection).thenReturn(connection);

            assertTrue(ConfDB.deleteName(name));

            assertFalse(Constants.containsKey(name));
            assertFalse(Constants.getAllKeys().contains(name));
        }

        verify(connection).prepareStatement(deleteSql);
        verify(statement).setString(1, name);
        verify(statement).execute();
    }

    @Test
    void getConfForJspMatchesHierarchicalPathsAndKnownFileExtensions() {
        assertTrue(containsConfiguration(ConfDB.getConfForJsp("apps.gallery"), "galleryImageQuality"));
        assertTrue(containsConfiguration(ConfDB.getConfForJsp("gallery.jsp"), "galleryImageQuality"));
        assertTrue(containsConfiguration(ConfDB.getConfForJsp("/components/gallery/gallery.jsp"), "galleryImageQuality"));
    }

    @Test
    void getConfForJspMatchesAnyCompleteHierarchySegment() {
        assertTrue(containsConfiguration(ConfDB.getConfForJsp("security"), "oauth2_githubClientId"));
        assertTrue(containsConfiguration(ConfDB.getConfForJsp("oauth2"), "oauth2_githubClientId"));
    }

    @Test
    void getConfForJspDoesNotMatchPartialModuleNames() {
        String partialMatchVariable = "partialModuleNameTest";
        Constants.setString(partialMatchVariable, "", "apps.formmail", "Test variable for a partial module-name match");
        List<ConfDetails> formConfiguration = ConfDB.getConfForJsp("form");

        assertTrue(containsConfiguration(formConfiguration, "formmailAllowedRecipients"));
        assertFalse(containsConfiguration(formConfiguration, partialMatchVariable));
    }

    @Test
    void getConfForJspPreservesLegacyAliases() {
        assertTrue(containsConfiguration(ConfDB.getConfForJsp("forms"), "formmailAllowedRecipients"));
        assertTrue(containsConfiguration(ConfDB.getConfForJsp("reservations"), "reservationAllDayStartTime"));
        assertTrue(containsConfiguration(ConfDB.getConfForJsp("related_pages"), "RelatedPagesDBCacheMinutes"));
        assertTrue(containsConfiguration(ConfDB.getConfForJsp("dynamic_tags"), "navbarSeparator"));
        assertTrue(containsConfiguration(ConfDB.getConfForJsp("banner_system"), "bannerCampaignParamName"));
    }

    @Test
    void refreshVariableRestoresDefaultThroughRuntimeSideEffects() {
        String name = "pathFilterBlockedPaths";
        String defaultValue = ConfDB.getOldValue(name);
        String valueSql = "SELECT value FROM " + ConfDB.CONF_TABLE_NAME + " WHERE name=?";
        String countSql = "SELECT COUNT(*) FROM " + ConfDB.CONF_TABLE_NAME + " WHERE name=?";
        Constants.setString(name, "custom-blocked-path");

        try (MockedStatic<PathFilter> pathFilter = mockStatic(PathFilter.class);
                MockedConstruction<SimpleQuery> queries = mockConstruction(SimpleQuery.class, (query, context) -> {
                    when(query.forString(valueSql, name)).thenReturn(null);
                    when(query.forInt(countSql, name)).thenReturn(0);
                })) {
            ConfDB.refreshVariable(name);

            assertEquals(2, queries.constructed().size());
            verify(queries.constructed().get(0)).forString(valueSql, name);
            verify(queries.constructed().get(1)).forInt(countSql, name);
            pathFilter.verify(PathFilter::resetBlockedPaths);
            assertEquals(defaultValue, Constants.getString(name));
        }
    }

    @Test
    void refreshVariablePreservesExplicitEmptyDefaultAfterRemoteClusterReset() {
        String name = "configurationEmptyDefaultTest";
        String valueSql = "SELECT value FROM " + ConfDB.CONF_TABLE_NAME + " WHERE name=?";
        String countSql = "SELECT COUNT(*) FROM " + ConfDB.CONF_TABLE_NAME + " WHERE name=?";
        ConfDetails defaultConf = new ConfDetails(name, "");

        try (MockedStatic<Constants> constants = mockStatic(Constants.class);
                MockedConstruction<SimpleQuery> queries = mockConstruction(SimpleQuery.class, (query, context) -> {
                    when(query.forString(valueSql, name)).thenReturn(null);
                    when(query.forInt(countSql, name)).thenReturn(0);
                })) {
            constants.when(Constants::getAllValues).thenReturn(List.of(defaultConf));

            ConfDB.refreshVariable(name);

            constants.verify(() -> Constants.setString(name, ""));
            constants.verify(() -> Constants.deleteConstant(name), never());
        }
    }

    @Test
    void refreshVariableRemovesRuntimeValueWithoutDefaultAfterRemoteClusterReset() {
        String name = "pathFilterBlockedPaths";
        String valueSql = "SELECT value FROM " + ConfDB.CONF_TABLE_NAME + " WHERE name=?";
        String countSql = "SELECT COUNT(*) FROM " + ConfDB.CONF_TABLE_NAME + " WHERE name=?";

        try (MockedStatic<Constants> constants = mockStatic(Constants.class);
                MockedStatic<PathFilter> pathFilter = mockStatic(PathFilter.class);
                MockedConstruction<SimpleQuery> queries = mockConstruction(SimpleQuery.class, (query, context) -> {
                    when(query.forString(valueSql, name)).thenReturn(null);
                    when(query.forInt(countSql, name)).thenReturn(0);
                })) {
            constants.when(Constants::getAllValues).thenReturn(List.of());

            ConfDB.refreshVariable(name);

            pathFilter.verify(PathFilter::resetBlockedPaths);
            constants.verify(() -> Constants.deleteConstant(name));
            constants.verify(() -> Constants.setString(name, ""), never());
        }
    }

    @Test
    void refreshVariableRestoresLinkTypeDefaultAfterRemoteClusterReset() {
        String name = "linkType";
        String defaultValue = String.valueOf(Constants.LINK_TYPE_HTML);
        String valueSql = "SELECT value FROM " + ConfDB.CONF_TABLE_NAME + " WHERE name=?";
        String countSql = "SELECT COUNT(*) FROM " + ConfDB.CONF_TABLE_NAME + " WHERE name=?";
        ConfDetails defaultConf = new ConfDetails(name, defaultValue);

        try (MockedStatic<Constants> constants = mockStatic(Constants.class);
                MockedConstruction<SimpleQuery> queries = mockConstruction(SimpleQuery.class, (query, context) -> {
                    when(query.forString(valueSql, name)).thenReturn(null);
                    when(query.forInt(countSql, name)).thenReturn(0);
                })) {
            constants.when(Constants::getAllValues).thenReturn(List.of(defaultConf));

            ConfDB.refreshVariable(name);

            assertEquals(2, queries.constructed().size());
            verify(queries.constructed().get(0)).forString(valueSql, name);
            verify(queries.constructed().get(1)).forInt(countSql, name);
            constants.verify(() -> Constants.setInt(name, Constants.LINK_TYPE_HTML));
        }
    }

    @Test
    void refreshVariablePreservesEmptyRuntimeValueForNullDatabaseRow() {
        String name = "configurationNullDatabaseValueTest";
        String valueSql = "SELECT value FROM " + ConfDB.CONF_TABLE_NAME + " WHERE name=?";
        String countSql = "SELECT COUNT(*) FROM " + ConfDB.CONF_TABLE_NAME + " WHERE name=?";

        try (MockedStatic<Constants> constants = mockStatic(Constants.class);
                MockedConstruction<SimpleQuery> queries = mockConstruction(SimpleQuery.class, (query, context) -> {
                    when(query.forString(valueSql, name)).thenReturn(null);
                    when(query.forInt(countSql, name)).thenReturn(1);
                })) {
            ConfDB.refreshVariable(name);

            assertEquals(2, queries.constructed().size());
            constants.verify(() -> Constants.setString(name, ""));
        }
    }

    private boolean containsConfiguration(List<ConfDetails> configuration, String name) {
        return configuration.stream().anyMatch(item -> name.equals(item.getName()));
    }

    private static Stream<Arguments> modernDefaults() {
        return Stream.of(
                Arguments.of("defaultSkin", "webjet9"),
                Arguments.of("auditJpaDisabledEntities", ""),
                Arguments.of("mariaDbDefaultEngine", "InnoDB"),
                Arguments.of("sk.iway.iwcm.qa.AddAction.sendAdminMail.url", "/apps/qa/admin/"),
                Arguments.of("xsrfParamNameExceptionSystem", XSRF_PARAM_NAME_EXCEPTION_SYSTEM),
                Arguments.of("insertScriptCacheMinutes", "60"));
    }

    private static Stream<String> consolidatedDefaultNames() {
        return CONSOLIDATED_DEFAULT_NAMES.stream();
    }
}
