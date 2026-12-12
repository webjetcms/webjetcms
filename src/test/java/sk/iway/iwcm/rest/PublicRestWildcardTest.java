package sk.iway.iwcm.rest;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.test.BaseWebjetTest;

/** Exercises the public handlers that read wildcard arguments from the matched URL. */
class PublicRestWildcardTest extends BaseWebjetTest {
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new DocRestController(), new PropertiesRestController()).build();

    static String[] apiBases() {
        String base = "/rest/v1/";
        return new String[]{base, PublicRestPaths.legacyPath(base)};
    }

    @ParameterizedTest
    @MethodSource("apiBases")
    void resolvesDocumentIdAndNestedVirtualPath(String base) throws Exception {
        String oldIps = Constants.getString("restAllowedIpAddresses-DocRestController");
        try (var documents = mockStatic(DocDB.class)) {
            Constants.setString("restAllowedIpAddresses-DocRestController", "127.0.0.1");
            DocDB db = mock(DocDB.class);
            documents.when(DocDB::getInstance).thenReturn(db);
            mvc.perform(get(base + "documents/50124")).andExpect(status().isOk());
            verify(db).getDoc(50124);

            mvc.perform(get(base + "documents/en/gallery/home-html")).andExpect(status().isOk());
            documents.verify(() -> DocDB.getDocIdFromURL("/en/gallery/home.html", null));
        } finally {
            Constants.setString("restAllowedIpAddresses-DocRestController", oldIps);
        }
    }

    @ParameterizedTest
    @MethodSource("apiBases")
    void substitutesArgumentsFollowingTheTranslationKey(String base) throws Exception {
        String oldIps = Constants.getString("restAllowedIpAddresses-PropertiesRestController");
        String oldKeys = Constants.getString("propertiesRestControllerAllowedKeysPrefixes");
        try (var translations = mockStatic(Prop.class)) {
            Constants.setString("restAllowedIpAddresses-PropertiesRestController", "127.0.0.1");
            Constants.setString("propertiesRestControllerAllowedKeysPrefixes", "test.");
            Prop prop = mock(Prop.class);
            translations.when(() -> Prop.getInstance("sk")).thenReturn(prop);
            when(prop.getText("test.args")).thenReturn("{1} in field {0}");
            mvc.perform(get(base + "property/sk/test.args/4/name"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("name in field 4")));
        } finally {
            Constants.setString("restAllowedIpAddresses-PropertiesRestController", oldIps);
            Constants.setString("propertiesRestControllerAllowedKeysPrefixes", oldKeys);
        }
    }
}
