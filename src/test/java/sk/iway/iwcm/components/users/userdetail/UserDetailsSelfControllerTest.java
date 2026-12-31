package sk.iway.iwcm.components.users.userdetail;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.Optional;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.common.UserTools;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;
import sk.iway.iwcm.users.UserDetails;
import sk.iway.iwcm.users.UsersDB;

class UserDetailsSelfControllerTest {

    private static final long SELF_ID = 123L;
    private static final long ATTACKER_SELECTED_ID = 999L;
    private static final String NEW_PASSWORD = "attacker-selected-password";

    @Test
    void shouldRejectDifferentBodyIdBeforeChangingPassword() {
        UserDetailsSelfRepository repository = mock(UserDetailsSelfRepository.class);
        UserDetailsService service = mock(UserDetailsService.class);

        try (MockedStatic<InitServlet> initServlet = mockStatic(InitServlet.class);
                MockedStatic<Constants> constants = mockStatic(Constants.class);
                MockedStatic<UserDetailsService> passwordService = mockStatic(UserDetailsService.class);
                MockedStatic<WebjetEventPublisher> events = mockStatic(WebjetEventPublisher.class)) {
            initServlet.when(InitServlet::isTypeCloud).thenReturn(false);
            constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(false);

            UserDetailsSelfController controller = createController(repository, service);
            UserDetailsSelfEntity submitted = new UserDetailsSelfEntity();
            submitted.setId(ATTACKER_SELECTED_ID);
            submitted.setPassword(NEW_PASSWORD);

            assertThrows(ConstraintViolationException.class, () -> controller.edit(SELF_ID, submitted));

            passwordService.verifyNoInteractions();
            verify(repository, never()).save(any());
        }
    }

    @Test
    void shouldRejectPasswordChangeOutsideAccountDomainBeforeSavingProfile() {
        UserDetailsSelfRepository repository = repositoryWithSelf();
        try (var initServlet = mockStatic(InitServlet.class); var constants = mockStatic(Constants.class);
                var passwordService = mockStatic(UserDetailsService.class); var users = mockStatic(UsersDB.class);
                var events = mockStatic(WebjetEventPublisher.class)) {
            passwordService.when(UserDetailsService::isUsersSplitByDomain).thenReturn(true);
            users.when(() -> UsersDB.getUser((int)SELF_ID)).thenReturn(null);
            UserDetailsSelfController controller = createController(repository, mock(UserDetailsService.class));
            UserDetailsSelfEntity submitted = new UserDetailsSelfEntity();
            submitted.setPassword(NEW_PASSWORD);

            IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> controller.edit(SELF_ID, submitted));

            assertEquals("datatables.error.domainId", error.getMessage());
            users.verify(() -> UsersDB.getUser((int)SELF_ID));
            verify(repository, never()).save(any());
            passwordService.verify(() -> UserDetailsService.savePassword(NEW_PASSWORD, (int)SELF_ID), never());
        }
    }

    @ParameterizedTest
    @CsvSource({"false, " + NEW_PASSWORD, "true, " + NEW_PASSWORD, "true, " + UserTools.PASS_UNCHANGED})
    void shouldUseSavedIdAsPasswordTargetForPayloadWithoutId(boolean splitByDomain, String password) {
        UserDetailsSelfRepository repository = repositoryWithSelf();
        UserDetailsService service = mock(UserDetailsService.class);

        try (MockedStatic<InitServlet> initServlet = mockStatic(InitServlet.class);
                MockedStatic<Constants> constants = mockStatic(Constants.class);
                MockedStatic<UserDetailsService> passwordService = mockStatic(UserDetailsService.class);
                MockedStatic<UsersDB> users = mockStatic(UsersDB.class);
                MockedStatic<WebjetEventPublisher> events = mockStatic(WebjetEventPublisher.class)) {
            initServlet.when(InitServlet::isTypeCloud).thenReturn(false);
            constants.when(() -> Constants.getBoolean("enableStaticFilesExternalDir")).thenReturn(false);
            constants.when(Constants::getServletContext).thenReturn(new MockServletContext());
            passwordService.when(UserDetailsService::isUsersSplitByDomain).thenReturn(splitByDomain);
            if (splitByDomain && NEW_PASSWORD.equals(password)) {
                users.when(() -> UsersDB.getUser((int)SELF_ID)).thenReturn(mock(UserDetails.class));
            }
            passwordService.when(() -> UserDetailsService.savePassword(password, (int)SELF_ID)).thenReturn(true);

            UserDetailsSelfController controller = createController(repository, service);
            UserDetailsSelfEntity submitted = new UserDetailsSelfEntity();
            submitted.setPassword(password);

            controller.edit(SELF_ID, submitted);

            verify(repository).save(any());
            passwordService.verify(() -> UserDetailsService.savePassword(password, (int)SELF_ID));
            passwordService.verify(() -> UserDetailsService.savePassword(password, (int)ATTACKER_SELECTED_ID), never());
        }
    }

    private UserDetailsSelfRepository repositoryWithSelf() {
        UserDetailsSelfRepository repository = mock(UserDetailsSelfRepository.class);
        UserDetailsSelfEntity stored = new UserDetailsSelfEntity();
        stored.setId(SELF_ID);
        when(repository.existsById(SELF_ID)).thenReturn(true);
        when(repository.findById(SELF_ID)).thenReturn(Optional.of(stored));
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        return repository;
    }

    private UserDetailsSelfController createController(UserDetailsSelfRepository repository, UserDetailsService service) {
        Identity currentUser = mock(Identity.class);
        when(currentUser.getUserId()).thenReturn((int)SELF_ID);

        Validator validator = mock(Validator.class);
        doReturn(Collections.emptySet()).when(validator).validate(any());

        UserDetailsSelfController controller = new UserDetailsSelfController(repository, service) {
            @Override
            public Identity getUser() {
                return currentUser;
            }

            @Override
            public void afterSave(UserDetailsSelfEntity entity, UserDetailsSelfEntity saved) {
                // Password target is asserted directly; unrelated session refresh is out of scope here.
            }

            @Override
            public void throwConstraintViolation(String errorKey) {
                throw new ConstraintViolationException(errorKey, Collections.emptySet());
            }

            @Override
            public void throwError(String errorKey) {
                throw new IllegalArgumentException(errorKey);
            }
        };
        controller.setValidator(validator);
        return controller;
    }
}
