package sk.iway.iwcm.components.users.userdetail;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.util.Map;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Identity;
import sk.iway.iwcm.InitServlet;

/** Tests specification composition with mocked Criteria API and persistence, without a database. */
class UserDetailsSelfSearchTest {

    @SuppressWarnings("unchecked")
    @ParameterizedTest
    @CsvSource({"false, ''", "true, ''", "false, 999", "true, 999", "false, 123", "true, 123"})
    void shouldConjoinMandatorySelfIdAtRepositoryBoundary(boolean export, String clientId) {
        try (var init = mockStatic(InitServlet.class); var constants = mockStatic(Constants.class)) {
            constants.when(() -> Constants.getString(any(String.class))).thenReturn("");
            constants.when(Constants::getInstallName).thenReturn("f001-test");
            try (var audit = mockStatic(Adminlog.class)) {
                Identity user = mock(Identity.class);
                when(user.getUserId()).thenReturn(123);
                UserDetailsSelfRepository repository = mock(UserDetailsSelfRepository.class);
                UserDetailsSelfController controller = new UserDetailsSelfController(repository, mock(UserDetailsService.class)) {
                    @Override
                    public Identity getUser() {
                        return user;
                    }
                };
                MockHttpServletRequest request = new MockHttpServletRequest();
                request.setParameter("export", Boolean.toString(export));
                controller.setRequest(request);

                Root<UserDetailsSelfEntity> root = mock(Root.class);
                Path<Long> id = mock(Path.class);
                when(root.<Long>get("id")).thenReturn(id);
                doReturn(Long.class).when(id).getJavaType();
                CriteriaBuilder builder = mock(CriteriaBuilder.class);
                Predicate self = mock(Predicate.class);
                Predicate foreign = mock(Predicate.class);
                Predicate combined = mock(Predicate.class);
                when(builder.equal(id, 123L)).thenReturn(self);
                when(builder.equal(id, 999L)).thenReturn(foreign);
                when(builder.and(any(Predicate[].class))).thenAnswer(invocation -> {
                    Predicate[] actual = (Predicate[])invocation.getRawArguments()[0];
                    Predicate[] expected = clientId.isEmpty() ? new Predicate[] {self}
                        : new Predicate[] {"999".equals(clientId) ? foreign : self, self};
                    assertArrayEquals(expected, actual);
                    return combined;
                });

                var pageable = PageRequest.of(0, 10);
                Page<UserDetailsSelfEntity> result = Page.empty(pageable);
                when(repository.findAll(any(Specification.class), eq(pageable))).thenAnswer(invocation -> {
                    Specification<UserDetailsSelfEntity> spec = invocation.getArgument(0);
                    assertSame(combined, spec.toPredicate(root, null, builder));
                    return result;
                });
                Map<String, String> params = clientId.isEmpty() ? Map.of() : Map.of("searchId", clientId);

                assertSame(result, controller.findByColumns(params, pageable, new UserDetailsSelfEntity()));
                verify(repository).findAll(any(Specification.class), eq(pageable));
                verify(builder).and(any(Predicate[].class));
            }
        }
    }
}
