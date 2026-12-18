package sk.iway.iwcm.system.spring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.HttpServletRequest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.context.support.TestPropertySourceUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import sk.iway.iwcm.setup.SetupSecurityConfiguration;

class SetupSecurityConfigurationTest {

    private static final String SETUP_TOKEN = "0123456789abcdef";
    private static final String SETUP_URL = "/wjerrorpages/setup/probe";
    private static final String SETUP_FINISH_URL = "/wjerrorpages/setup/finish";

    @Test
    void missingOrShortSetupTokenPreventsSecurityContextStartup() {
        assertTokenConfigurationFailure(null);
        assertTokenConfigurationFailure("too-short");
        assertTokenConfigurationFailure("x".repeat(WebjetSetupProperties.MINIMUM_TOKEN_LENGTH - 1));
        assertTokenConfigurationFailure(" ".repeat(WebjetSetupProperties.MINIMUM_TOKEN_LENGTH));
    }

    @ParameterizedTest
    @CsvSource({"x, 72", "á, 36"})
    void setupAccepts72Utf8BytesAndRejects73(String character, int count) throws Exception {
        String token = character.repeat(count);
        try (AnnotationConfigWebApplicationContext applicationContext = createContext(token)) {
            MockMvcBuilders.webAppContextSetup(applicationContext)
                .apply(springSecurity())
                .build()
                .perform(formLogin().user("setup").password(token))
                .andExpect(redirectedUrl("/wjerrorpages/setup/setup"));
        }

        assertEquals("webjet.setup.token must not exceed 72 bytes in UTF-8",
            assertTokenConfigurationFailure(token + "x"));
    }

    @Test
    void setupLoginProtectsRemoteSetupAndDeniesUnrelatedUrls() throws Exception {
        try (AnnotationConfigWebApplicationContext applicationContext = createContext(SETUP_TOKEN)) {
            assertTrue(applicationContext.containsBean("springSecurityFilterChain"));
            MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(applicationContext)
                .apply(springSecurity())
                .build();

            mockMvc.perform(get(SETUP_URL).header("Host", "remote.example"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

            mockMvc.perform(formLogin().user("setup").password("incorrect-token"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error"));

            MvcResult login = mockMvc.perform(formLogin().user("setup").password(SETUP_TOKEN))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/wjerrorpages/setup/setup"))
                .andReturn();
            MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);

            mockMvc.perform(get(SETUP_URL).session(session).header("Host", "remote.example"))
                .andExpect(status().isOk())
                .andExpect(content().string("setup"));

            mockMvc.perform(get("/unrelated").session(session))
                .andExpect(status().isForbidden());
        }
    }

    private String assertTokenConfigurationFailure(String token) {
        RuntimeException exception = assertThrows(RuntimeException.class, () -> createContext(token));
        Throwable cause = exception;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        assertInstanceOf(IllegalStateException.class, cause);
        assertTrue(cause.getMessage().contains(WebjetSetupProperties.TOKEN_PROPERTY));
        return cause.getMessage();
    }

    /** A browser keeps the same session between the initial request and the login form. */
    @ParameterizedTest
    @CsvSource({
        "/, /wjerrorpages/setup/setup",
        "/admin/, /wjerrorpages/setup/setup",
        "/wjerrorpages/setup/setup?language=en, http://localhost/wjerrorpages/setup/setup?language=en&continue"
    })
    void returnsToSetupAfterLogin(String path, String destination) throws Exception {
        try (var context = createContext(SETUP_TOKEN)) {
            MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
            MockHttpSession session = new MockHttpSession();
            mvc.perform(get(path).session(session).accept("text/html"))
                .andExpect(redirectedUrl("/login"));
            mvc.perform(post("/login").session(session).with(csrf())
                    .param("username", "setup").param("password", SETUP_TOKEN))
                .andExpect(redirectedUrl(destination));
        }
    }

    @Test
    void setupLoginDoesNotSurviveApplicationRestart() throws Exception {
        MockHttpSession session;
        try (var context = createContext(SETUP_TOKEN)) {
            MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
            MvcResult login = mvc.perform(formLogin().user("setup").password(SETUP_TOKEN))
                .andExpect(redirectedUrl("/wjerrorpages/setup/setup"))
                .andReturn();
            session = (MockHttpSession) login.getRequest().getSession(false);
            mvc.perform(get(SETUP_URL).session(session)).andExpect(status().isOk());
        }
        try (var restarted = createContext(SETUP_TOKEN)) {
            MockMvc mvc = MockMvcBuilders.webAppContextSetup(restarted).apply(springSecurity()).build();
            mvc.perform(get(SETUP_URL).session(session)).andExpect(redirectedUrl("/login"));
        }
    }

    @Test
    void setupPostRequiresCsrf() throws Exception {
        try (AnnotationConfigWebApplicationContext applicationContext = createContext(SETUP_TOKEN)) {
            MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(applicationContext)
                .apply(springSecurity())
                .build();

            MvcResult login = mockMvc.perform(formLogin().user("setup").password(SETUP_TOKEN))
                .andExpect(status().is3xxRedirection())
                .andReturn();
            MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);
            mockMvc.perform(post(SETUP_URL).session(session))
                .andExpect(status().isForbidden());

            mockMvc.perform(post(SETUP_URL).session(session).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string("setup"));
        }
    }

    @Test
    void completingSetupCanInvalidateTheAuthenticatedSession() throws Exception {
        try (AnnotationConfigWebApplicationContext applicationContext = createContext(SETUP_TOKEN)) {
            MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(applicationContext)
                .apply(springSecurity())
                .build();

            MvcResult login = mockMvc.perform(formLogin().user("setup").password(SETUP_TOKEN))
                .andReturn();
            MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);

            mockMvc.perform(post(SETUP_FINISH_URL).session(session).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string("finished"));

            assertTrue(session.isInvalid());
            mockMvc.perform(get(SETUP_URL))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
        }
    }

    private AnnotationConfigWebApplicationContext createContext(String token) {
        AnnotationConfigWebApplicationContext applicationContext = new AnnotationConfigWebApplicationContext();
        applicationContext.setServletContext(new MockServletContext());
        if (token != null) {
            TestPropertySourceUtils.addInlinedPropertiesToEnvironment(applicationContext, WebjetSetupProperties.TOKEN_PROPERTY + "=" + token);
        }
        applicationContext.register(TestConfiguration.class);
        try {
            applicationContext.refresh();
            return applicationContext;
        } catch (RuntimeException ex) {
            applicationContext.close();
            throw ex;
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @Import({
        SetupSecurityConfiguration.class,
        SetupProbeController.class
    })
    static class TestConfiguration {
    }

    @RestController
    static class SetupProbeController {

        @GetMapping({SETUP_URL, "/unrelated"})
        String getProbe() {
            return "setup";
        }

        @PostMapping(SETUP_URL)
        String postProbe() {
            return "setup";
        }

        @PostMapping(SETUP_FINISH_URL)
        String finishSetup(HttpServletRequest request) {
            request.getSession(false).invalidate();
            return "finished";
        }
    }
}
