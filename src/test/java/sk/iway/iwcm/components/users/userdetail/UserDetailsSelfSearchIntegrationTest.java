package sk.iway.iwcm.components.users.userdetail;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import jakarta.persistence.EntityManager;
import jakarta.validation.Validator;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockServletContext;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;
import sk.iway.iwcm.common.UserTools;
import sk.iway.iwcm.system.spring.events.WebjetEventPublisher;

import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.test.TemporaryJpaTables;

/** Exercises self search, export and editing with two stored accounts. */
class UserDetailsSelfSearchIntegrationTest extends BaseWebjetTest {
    private static TemporaryJpaTables tables;
    private EntityManager entityManager;
    private UserDetailsSelfRepository repository;
    private UserDetailsSelfController controller;
    private UserDetailsService service;
    private MockedStatic<InitServlet> init;
    private MockedStatic<Constants> constants;
    private MockedStatic<Adminlog> audit;

    @BeforeAll
    static void openFactory() throws Exception {
        tables = TemporaryJpaTables.open(List.of("users"), UserDetailsSelfEntity.class, UserDetailsBasic.class);
    }

    @AfterAll
    static void closeFactory() throws Exception {
        if (tables != null) tables.close();
    }

    @BeforeEach
    void insertDummyUsers() {
        init = mockStatic(InitServlet.class);
        constants = mockStatic(Constants.class);
        constants.when(() -> Constants.getString(any(String.class))).thenReturn("");
        constants.when(Constants::getInstallName).thenReturn("f001-test");
        audit = mockStatic(Adminlog.class);
        constants.when(Constants::getServletContext).thenReturn(new MockServletContext());
        entityManager = tables.createEntityManager();
        repository = new JpaRepositoryFactory(entityManager).getRepository(UserDetailsSelfRepository.class);
        entityManager.getTransaction().begin();
        entityManager.createNativeQuery("INSERT INTO users (user_id, login, first_name, last_name, email) VALUES"
            + " (123, 'f001-self', 'Dummy', 'Self', 'self@example.invalid'),"
            + " (999, 'f001-other', 'Dummy', 'Other', 'other@example.invalid')").executeUpdate();
        service = mock(UserDetailsService.class);
        Identity user = mock(Identity.class);
        when(user.getUserId()).thenReturn(123);
        controller = new UserDetailsSelfController(repository, service) {
            @Override
            public Identity getUser() {
                return user;
            }
        };
        Validator validator = mock(Validator.class);
        when(validator.validate(any())).thenReturn(Collections.emptySet());
        controller.setValidator(validator);
    }

    @AfterEach
    void rollbackDummyUsers() {
        try {
            if (entityManager != null) {
                if (entityManager.getTransaction().isActive()) entityManager.getTransaction().rollback();
                entityManager.close();
            }
        } finally {
            if (audit != null) audit.close();
            if (constants != null) constants.close();
            if (init != null) init.close();
        }
    }

    static Stream<Arguments> searches() {
        return Stream.of(
            Arguments.of(false, true, Map.of(), List.of(123L)),
            Arguments.of(true, false, Map.of(), List.of(123L)),
            Arguments.of(true, true, Map.of("searchId", "999"), List.of()),
            Arguments.of(false, true, Map.of("searchId", "range:1-1000"), List.of(123L))
        );
    }

    /** Executes the inherited search/export route with real repository specifications and SQL. */
    @ParameterizedTest
    @MethodSource("searches")
    void searchAndExportRestrictTheDatabaseQuery(boolean export, boolean paged, Map<String, String> filters, List<Long> expected) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/admin/rest/user-self/search/findByColumns");
        request.setParameter("export", Boolean.toString(export));
        controller.setRequest(request);
        assertEquals(2, repository.count(), "Both dummy accounts must be present before the scoped query");

        var page = controller.findByColumns(filters, paged ? PageRequest.of(0, 1) : null, new UserDetailsSelfEntity());

        assertEquals(expected, page.getContent().stream().map(UserDetailsSelfEntity::getId).toList());
        assertEquals(expected.size(), page.getTotalElements());
        assertEquals(export, controller.isExporting());
    }

    /** Keeps the normal self read/edit path and checks the persisted result after a reload. */
    @Test
    void selfReadAndEditStillWork() {
        try (var password = mockStatic(UserDetailsService.class); var events = mockStatic(WebjetEventPublisher.class)) {
            var own = controller.getOne(123L);
            assertEquals("f001-self", own.getLogin());
            assertEquals(UserTools.PASS_UNCHANGED, own.getPassword());
            UserDetailsSelfEntity submitted = new UserDetailsSelfEntity();
            submitted.setFirstName("Updated dummy");
            submitted.setEmail("updated@example.invalid");
            submitted.setPassword(UserTools.PASS_UNCHANGED);

            controller.edit(123L, submitted);
            entityManager.flush();
            entityManager.clear();

            assertEquals("Updated dummy", repository.findById(123L).orElseThrow().getFirstName());
            assertEquals("updated@example.invalid", repository.findById(123L).orElseThrow().getEmail());
            assertEquals("other@example.invalid", repository.findById(999L).orElseThrow().getEmail());
            password.verify(() -> UserDetailsService.savePassword(UserTools.PASS_UNCHANGED, 123));
            verify(service).updateSelf(any(), eq(controller.getUser()), any());
        }
    }
}
