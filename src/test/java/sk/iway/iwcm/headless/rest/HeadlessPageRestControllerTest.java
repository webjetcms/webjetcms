package sk.iway.iwcm.headless.rest;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import sk.iway.iwcm.headless.dto.PageResponse;
import sk.iway.iwcm.headless.service.HeadlessNavigationService;
import sk.iway.iwcm.headless.service.HeadlessPageService;

class HeadlessPageRestControllerTest {

    private HeadlessPageService headlessPageService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        headlessPageService = mock(HeadlessPageService.class);
        HeadlessPageRestController controller = spy(new HeadlessPageRestController(
                headlessPageService, mock(HeadlessNavigationService.class)));
        doReturn(true).when(controller).isIpAddressAllowed(any(HttpServletRequest.class));
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new HeadlessExceptionHandler())
                .build();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/rest/v1/headless", HeadlessPageRestController.COMPATIBILITY_PATH})
    void getPageByPathNormalizesPathBeforeResolvingPage(String base) throws Exception {
        PageResponse page = new PageResponse();
        page.setDocId(12);
        page.setTitle("News");
        page.setVirtualPath("/news");

        when(headlessPageService.resolvePage(eq("/news"), eq(""), eq(false),
                any(HttpServletRequest.class), any(HttpServletResponse.class))).thenReturn(page);

        mockMvc.perform(get(base + "/pages/by-path").param("path", "news"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("\"docId\":12")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("\"virtualPath\":\"/news\"")));
    }

    @Test
    void getPageByPathRejectsEmptyPath() throws Exception {
        mockMvc.perform(get("/rest/v1/headless/pages/by-path").param("path", "   "))
                .andExpect(status().isBadRequest())
            .andExpect(content().string(org.hamcrest.Matchers.containsString(
                "Path parameter is required.")));
    }
}
