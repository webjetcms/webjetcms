package sk.iway.iwcm.dmail.rest;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import jakarta.validation.Validator;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.*;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.users.userdetail.UserDetailsRepository;
import sk.iway.iwcm.dmail.DmailUtil;
import sk.iway.iwcm.dmail.jpa.*;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.datatable.DatatableRequest;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.UserDetails;
import sk.iway.iwcm.users.UserGroupsDB;
import sk.iway.iwcm.users.UsersDB;

/** Mocked repository variant of the campaign scope contract; no database or mail delivery. */
class EmailsCampaignScopeTest extends EmailsCampaignScopeContract {
    private final List<EmailsEntity> rows = new ArrayList<>();
    private final List<CampaingsEntity> campaigns = new ArrayList<>();

    @Override
    void openRepositories() {
        emails = mock(EmailsRepository.class);
        camps = mock(CampaingsRepository.class);
        campaigns.add(campaign(11, 3));
        campaigns.add(campaign(12, 4));
        campaigns.add(campaign(13, 1));
        rows.add(recipient(7, 11, 3, -1));
        rows.add(recipient(8, -41, 3, 52));
        rows.add(recipient(9, -987, 3, 52));
        when(camps.findById(anyLong())).thenAnswer(c -> campaigns.stream().filter(e -> e.getId().equals(c.getArgument(0))).findFirst());
        when(camps.findFirstByIdAndDomainId(anyLong(), anyInt())).thenAnswer(c -> campaigns.stream()
            .filter(e -> e.getId().equals(c.getArgument(0)) && e.getDomainId().equals(c.getArgument(1))).findFirst());
        when(emails.existsById(7L)).thenReturn(true);
        when(emails.findFirstByIdAndDomainId(7L, 3)).thenAnswer(c -> Optional.of(rows.get(0)));
        when(emails.findById(7L)).thenAnswer(c -> Optional.of(rows.get(0)));
        when(emails.save(any())).thenAnswer(c -> {
            EmailsEntity e = c.getArgument(0);
            if (e.getId() == null) e.setId(100L);
            rows.add(e);
            return e;
        });
        doAnswer(c -> { rows.removeIf(e -> e.getCampainId() == -41L && e.getDomainId() == currentDomain && e.getRecipientUserId() != -1); return null; })
            .when(emails).deleteByCampainIdAndDomainIdWhereRecipientUserIsSet(-41, 3);
        doAnswer(c -> { campaigns.stream().filter(e -> e.getId().equals(c.getArgument(1)) && e.getDomainId().equals(c.getArgument(2)))
            .forEach(e -> e.setUserGroupsIds(c.getArgument(0))); return null; })
            .when(camps).updateUserGroups(any(), anyLong(), anyInt());
    }

    @Override List<EmailsEntity> committedRows() { return rows; }
    @Override String committedGroups(long id) { return campaigns.stream().filter(e -> e.getId() == id).findFirst().orElseThrow().getUserGroupsIds(); }
    @Override void closeRepositories() { }

    @Override void assertNoWrites() {
        verify(emails, never()).save(any());
        verify(emails, never()).deleteByCampainIdAndDomainIdWhereRecipientUserIsSet(anyInt(), anyInt());
        verify(emails, never()).deleteCampainEmail(anyLong(), anyList(), anyInt());
        verify(camps, never()).updateUserGroups(any(), anyLong(), anyInt());
        audit.verifyNoInteractions();
        auditValues.verifyNoInteractions();
    }
}

/** Shared entry point assertions, also inherited by the real EclipseLink/MariaDB variant. */
abstract class EmailsCampaignScopeContract {
    protected EmailsRepository emails;
    protected CampaingsRepository camps;
    protected int currentDomain = 3;
    protected MockedStatic<Adminlog> audit;
    protected MockedStatic<RequestBean> auditValues;
    private final MockHttpServletRequest request = new MockHttpServletRequest(new MockServletContext());
    private MockedStatic<Constants> constants;
    private MockedStatic<InitServlet> init;
    private MockedStatic<CloudToolsForCore> domains;
    private MockedStatic<UsersDB> users;
    private MockedStatic<DmailUtil> dmail;
    private MockedStatic<Prop> props;
    private MockedStatic<UserGroupsDB> groups;
    private MockedStatic<WebjetEventPublisher> events;
    private EmailsRestController controller;
    private UserDetailsRepository userRepo;

    abstract void openRepositories();
    abstract List<EmailsEntity> committedRows();
    abstract String committedGroups(long id);
    abstract void closeRepositories();
    abstract void assertNoWrites();

    @BeforeEach
    void fixtures() {
        constants = mockStatic(Constants.class);
        constants.when(() -> Constants.getString(anyString())).thenReturn("");
        constants.when(Constants::getInstallName).thenReturn("dummy");
        constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(true);
        constants.when(Constants::getServletContext).thenReturn(request.getServletContext());
        init = mockStatic(InitServlet.class);
        domains = mockStatic(CloudToolsForCore.class);
        domains.when(CloudToolsForCore::getDomainId).thenAnswer(c -> currentDomain);
        props = mockStatic(Prop.class);
        Prop prop = mock(Prop.class);
        props.when(() -> Prop.getInstance(request)).thenReturn(prop);
        when(prop.getText(anyString())).thenAnswer(c -> c.getArgument(0));
        users = mockStatic(UsersDB.class);
        Identity actor = new Identity();
        actor.setUserId(41);
        users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(actor);
        UserDetails recipient = new UserDetails();
        recipient.setUserId(52);
        recipient.setEmail("recipient@example.invalid");
        users.when(() -> UsersDB.getUser(52)).thenReturn(recipient);
        dmail = mockStatic(DmailUtil.class);
        dmail.when(DmailUtil::getUnsubscribedEmails).thenReturn(Set.of());
        audit = mockStatic(Adminlog.class);
        auditValues = mockStatic(RequestBean.class);
        groups = mockStatic(UserGroupsDB.class);
        groups.when(UserGroupsDB::getInstance).thenReturn(mock(UserGroupsDB.class));
        events = mockStatic(WebjetEventPublisher.class);
        openRepositories();
        userRepo = mock(UserDetailsRepository.class);
        when(userRepo.getUserIdsByUserGroupsIds(eq("5"), anyString(), anyString(), anyString())).thenReturn(List.of(52));
        buildController();
    }

    private void buildController() {
        controller = new EmailsRestController(emails, camps, mock(StatClicksRepository.class), userRepo);
        controller.setRequest(request);
        Validator validator = mock(Validator.class);
        when(validator.validate(any(EmailsEntity.class))).thenReturn(Set.of());
        controller.setValidator(validator);
    }

    @AfterEach
    void cleanup() {
        try { closeRepositories(); }
        finally {
            for (MockedStatic<?> mocked : new MockedStatic<?>[] {events, groups, auditValues, audit, dmail, users, props, domains, init, constants}) {
                if (mocked != null) mocked.close();
            }
        }
    }

    /** Direct add and Editor create share the guarded insert/edit path, including generated ID normalization. */
    @ParameterizedTest
    @CsvSource({"false,own,true", "true,own,true", "false,foreign,false", "true,foreign,false",
        "false,missing,false", "true,missing,false", "false,largeMissing,false", "true,largeMissing,false", "false,temp,true", "true,temp,true",
        "false,otherTemp,true", "true,otherTemp,true", "false,shared,true", "true,shared,true",
        "false,cloudForeign,false", "true,cloudForeign,false", "false,global,true", "true,global,true"})
    void createChecksSecondaryCampaign(boolean editor, String scenario, boolean allowed) {
        long target = configure(scenario);
        buildController();
        request.setParameter("campainId", Long.toString(target));
        EmailsEntity input = new EmailsEntity("recipient@example.invalid");
        input.setId(7L); // Must never replace an existing recipient on create.
        input.setCampainId(12L);
        input.setSubject("forged");
        input.setDisabled(false);
        Runnable call = () -> {
            if (editor) {
                DatatableRequest<Long, EmailsEntity> data = new DatatableRequest<>();
                data.setAction("create"); data.setData(Map.of(7L, input));
                var response = controller.handleEditor(request, data);
                assertNull(response.getBody().getError());
                assertEquals(1, response.getBody().getData().size());
            } else assertEquals(201, controller.add(input).getStatusCode().value());
        };
        if (allowed) call.run();
        else {
            assertEquals("datatables.error.recordIsNotEditable", assertThrows(RuntimeException.class, call::run).getMessage());
            assertNoWrites();
        }
        assertStorage(allowed, target, false);
    }

    /** Neither an allowed outer recipient nor ids[]=-1 authorizes a different campaign. */
    @ParameterizedTest
    @CsvSource({"7,own,true", "-1,own,true", "7,foreign,false", "-1,foreign,false",
        "7,missing,false", "-1,missing,false", "7,largeMissing,false", "-1,largeMissing,false", "7,temp,true", "-1,temp,true",
        "7,otherTemp,true", "-1,otherTemp,true", "7,shared,true", "-1,shared,true",
        "7,cloudForeign,false", "-1,cloudForeign,false", "-1,global,true"})
    void addRecipientsChecksSecondaryCampaign(long outerId, String scenario, boolean allowed) {
        long target = configure(scenario);
        buildController();
        request.setParameter("customData", "{\"campaingId\":\"" + target + "\",\"emails\":\"5\",\"permissions\":\"\"}");
        var response = controller.action("addRecipients", new Long[] {outerId});
        assertEquals(200, response.getStatusCode().value());
        assertEquals(!allowed, response.getBody().getError() != null);
        if (!allowed) assertNoWrites();
        assertStorage(allowed, target, true);
    }

    /** The common editItem path rejects the secondary target too, without addressing F-096's recipient guard. */
    @Test
    void editItemRejectsForeignCampaignBeforeAnyPreparation() {
        request.setParameter("campainId", "12");
        assertThrows(RuntimeException.class, () -> controller.editItem(new EmailsEntity("recipient@example.invalid"), 7));
        assertNoWrites();
        assertStorage(false, 12, false);
    }

    @Test
    void malformedActionCannotReportSuccess() {
        request.setParameter("customData", "invalid");
        assertNotNull(controller.action("addRecipients", new Long[] {-1L}).getBody().getError());
        assertNoWrites();
        assertStorage(false, 999, true);
    }

    private long configure(String scenario) {
        if (scenario.equals("shared")) {
            constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(false);
            currentDomain = 1;
            return 12;
        }
        if (scenario.equals("cloudForeign")) {
            constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(false);
            init.when(InitServlet::isTypeCloud).thenReturn(true);
            return 12;
        }
        // Effective fixed/common URL scope is supplied by CloudToolsForCore, not hardcoded by the guard.
        if (scenario.equals("global")) { currentDomain = 1; return 13; }
        return switch (scenario) {
            case "own" -> 11; case "foreign" -> 12; case "missing" -> 999;
            case "largeMissing" -> 2147483648L; case "otherTemp" -> -987; default -> -1;
        };
    }

    private void assertStorage(boolean allowed, long target, boolean action) {
        List<EmailsEntity> rows = committedRows();
        assertEquals(allowed && (!action || target > 0) ? 4 : 3, rows.size());
        EmailsEntity original = rows.stream().filter(e -> e.getId() == 7L).findFirst().orElseThrow();
        assertEquals("existing7@example.invalid", original.getRecipientEmail());
        assertEquals(11L, original.getCampainId());
        assertTrue(rows.stream().anyMatch(e -> e.getCampainId() == -987L));
        if (allowed) {
            EmailsEntity added = rows.stream().filter(e -> "recipient@example.invalid".equals(e.getRecipientEmail())).findFirst().orElseThrow();
            assertEquals(target > 0 ? target : -41L, added.getCampainId());
            assertEquals(currentDomain, added.getDomainId());
            assertEquals(41, added.getCreatedByUserId());
            assertEquals(true, added.getDisabled());
            assertEquals(target > 0 ? "Subject " + target : "-", added.getSubject());
            assertEquals(target > 0 ? "/dummy/" + target : "-", added.getUrl());
            assertEquals(target > 0 ? "Sender " + target : "-", added.getSenderName());
            assertEquals(target > 0 ? "sender" + target + "@example.invalid" : "-", added.getSenderEmail());
        }
        for (long id : new long[] {11, 12, 13}) assertEquals(allowed && action && target == id ? "5" : "", committedGroups(id));
    }

    protected static CampaingsEntity campaign(long id, int domain) {
        CampaingsEntity e = new CampaingsEntity(); e.setId(id); e.setDomainId(domain);
        e.setSubject("Subject " + id); e.setUrl("/dummy/" + id); e.setSenderName("Sender " + id);
        e.setSenderEmail("sender" + id + "@example.invalid"); e.setUserGroupsIds("");
        e.setCreatedByUserId(987); // No new owner-only policy.
        return e;
    }

    protected static EmailsEntity recipient(long id, long campaignId, int domain, int userId) {
        EmailsEntity e = new EmailsEntity("existing" + id + "@example.invalid"); e.setId(id);
        e.setCampainId(campaignId); e.setDomainId(domain); e.setRecipientUserId(userId); e.setDisabled(true);
        return e;
    }
}
