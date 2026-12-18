package sk.iway.iwcm.system.spring.passkey;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.same;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.components.users.userdetail.UserDetailsEntity;
import sk.iway.iwcm.components.users.userdetail.UserDetailsRepository;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.system.datatable.DatatableRequest;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.UsersDB;

/** Verifies persisted passkey ownership through both DataTable deletion entry points. */
class PasskeyAdminRestControllerTest {
    private static final long CREDENTIAL_ID = 101L;
    private static final long CURRENT_USER_ID = 21L;
    private static final long OTHER_USER_ID = 22L;

    private final PasskeyCredentialRepository repository = mock(PasskeyCredentialRepository.class);
    private final UserDetailsRepository userRepository = mock(UserDetailsRepository.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private PasskeyAdminRestController controller;
    private MockedStatic<Constants> constants;
    private MockedStatic<UsersDB> users;
    private MockedStatic<WebjetEventPublisher> events;
    private MockedStatic<Prop> props;

    @BeforeEach
    void setUp() {
        constants = mockStatic(Constants.class);
        users = mockStatic(UsersDB.class);
        events = mockStatic(WebjetEventPublisher.class);
        props = mockStatic(Prop.class);
        Prop prop = mock(Prop.class);
        props.when(() -> Prop.getInstance(request)).thenReturn(prop);
        when(prop.getText(anyString())).thenAnswer(invocation -> invocation.getArgument(0));

        controller = new PasskeyAdminRestController(repository, userRepository);
        controller.setRequest(request);
        Identity user = mock(Identity.class);
        when(user.getLogin()).thenReturn("dummy-admin");
        users.when(() -> UsersDB.getCurrentUser(request)).thenReturn(user);
        users.when(UsersDB::getDomainId).thenReturn(1);
        UserDetailsEntity account = new UserDetailsEntity();
        account.setId(CURRENT_USER_ID);
        when(userRepository.findFirstByLoginAndDomainId("dummy-admin", 1)).thenReturn(Optional.of(account));
    }

    @AfterEach
    void tearDown() {
        props.close();
        events.close();
        users.close();
        constants.close();
    }

    /** An owner can delete the loaded credential through either supported entry point. */
    @ParameterizedTest(name = "own credential, Editor remove={0}")
    @ValueSource(booleans = {false, true})
    void deletesOwnStoredCredential(boolean editor) {
        PasskeyCredentialEntity stored = storedCredential(CURRENT_USER_ID);

        remove(editor, submittedCredential());

        verify(repository).delete(same(stored));
    }

    /** Claiming the current user in the payload must not authorize another account's credential. */
    @ParameterizedTest(name = "foreign credential with forged userId, Editor remove={0}")
    @ValueSource(booleans = {false, true})
    void rejectsForeignCredentialDespiteForgedOwner(boolean editor) {
        PasskeyCredentialEntity stored = storedCredential(OTHER_USER_ID);

        assertRejected(editor, submittedCredential());

        assertEquals(OTHER_USER_ID, stored.getUserId());
        verify(repository, never()).delete(any(PasskeyCredentialEntity.class));
        verify(repository, never()).getReferenceById(any());
    }

    /** Missing records produce the normal deletion failure without dereferencing a JPA proxy. */
    @ParameterizedTest(name = "missing credential, Editor remove={0}")
    @ValueSource(booleans = {false, true})
    void rejectsMissingCredential(boolean editor) {
        when(repository.existsById(CREDENTIAL_ID)).thenReturn(false);

        assertRejected(editor, submittedCredential());

        verify(repository, never()).delete(any(PasskeyCredentialEntity.class));
        verify(repository, never()).getReferenceById(any());
    }

    private PasskeyCredentialEntity storedCredential(long ownerId) {
        PasskeyCredentialEntity stored = new PasskeyCredentialEntity();
        stored.setId(CREDENTIAL_ID);
        stored.setUserId(ownerId);
        when(repository.existsById(CREDENTIAL_ID)).thenReturn(true);
        when(repository.findById(CREDENTIAL_ID)).thenReturn(Optional.of(stored));
        when(repository.getReferenceById(CREDENTIAL_ID)).thenReturn(stored);
        return stored;
    }

    private PasskeyCredentialEntity submittedCredential() {
        PasskeyCredentialEntity submitted = new PasskeyCredentialEntity();
        submitted.setUserId(CURRENT_USER_ID);
        return submitted;
    }

    private void remove(boolean editor, PasskeyCredentialEntity submitted) {
        if (editor) {
            assertEquals(200, controller.handleEditor(request, editorRequest(submitted)).getStatusCode().value());
        } else {
            assertEquals(Boolean.TRUE, controller.delete(CREDENTIAL_ID, submitted).getBody().get("result"));
        }
    }

    private void assertRejected(boolean editor, PasskeyCredentialEntity submitted) {
        if (editor) {
            RuntimeException exception = assertThrowsExactly(RuntimeException.class,
                    () -> controller.handleEditor(request, editorRequest(submitted)));
            assertEquals("editor.delete_error", exception.getMessage());
        } else {
            assertEquals(Boolean.FALSE, controller.delete(CREDENTIAL_ID, submitted).getBody().get("result"));
        }
    }

    private DatatableRequest<Long, PasskeyCredentialEntity> editorRequest(PasskeyCredentialEntity submitted) {
        DatatableRequest<Long, PasskeyCredentialEntity> data = new DatatableRequest<>();
        data.setAction("remove");
        data.setData(Map.of(CREDENTIAL_ID, submitted));
        return data;
    }
}
