package sk.iway.iwcm;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import sk.iway.iwcm.InitServlet.LicenseDomainMatch;

class InitServletTest {

    @Test
    void missingAndUnrestrictedLicensesProvideNoDomainList() {
        assertEquals(LicenseDomainMatch.UNAVAILABLE, InitServlet.checkLicenseDomain("portal.example", null));
        assertEquals(LicenseDomainMatch.UNAVAILABLE, InitServlet.checkLicenseDomain("portal.example", new String[] {""}));
    }

    @Test
    void onlyThePrimaryDomainHasTheTenCharacterLimit() {
        String tenCharacters = "webjet.net";
        assertEquals(LicenseDomainMatch.UNAVAILABLE,
                InitServlet.checkLicenseDomain(tenCharacters, new String[] {tenCharacters}));
        assertEquals(LicenseDomainMatch.MATCH,
                InitServlet.checkLicenseDomain(tenCharacters, new String[] {"", tenCharacters}));
        String[] domains = {tenCharacters, "ugkk.webjet.net"};
        assertEquals(LicenseDomainMatch.MATCH, InitServlet.checkLicenseDomain("ugkk.webjet.net", domains));
        assertEquals(LicenseDomainMatch.NO_MATCH, InitServlet.checkLicenseDomain("other.webjet.net", domains));
    }

    @Test
    void skipsSixteenCharacterAdditionalDomainsAndKeepsShorterEntries() {
        String sixteenCharacters = "admin.webjet.net";
        assertEquals(LicenseDomainMatch.UNAVAILABLE,
                InitServlet.checkLicenseDomain(sixteenCharacters, new String[] {"webjet.net", sixteenCharacters}));

        String[] domains = {"", "ugkk.webjet.net", sixteenCharacters};
        assertEquals(LicenseDomainMatch.MATCH, InitServlet.checkLicenseDomain("ugkk.webjet.net", domains));
        assertEquals(LicenseDomainMatch.NO_MATCH, InitServlet.checkLicenseDomain("cms.admin.webjet.net", domains));
    }

    @Test
    void singleLabelsAndPublicSuffixesAreNotLicenseDomainsForReset() {
        String[] domains = {".sk", "localhost", "co.uk"};
        assertEquals(LicenseDomainMatch.UNAVAILABLE, InitServlet.checkLicenseDomain("portal.sk", domains));
        assertEquals(LicenseDomainMatch.UNAVAILABLE, InitServlet.checkLicenseDomain("portal.co.uk", domains));
        assertEquals(LicenseDomainMatch.NO_MATCH,
                InitServlet.checkLicenseDomain("other.sk", new String[] {".sk", "firma.sk"}));
    }

    @ParameterizedTest
    @ValueSource(strings = {"firma.sk", "CMS.FIRMA.SK", "www.firma.sk", "portal.example.org"})
    void acceptsCompleteLicenseDomainsAndTheirSubdomains(String host) {
        assertEquals(LicenseDomainMatch.MATCH,
                InitServlet.checkLicenseDomain(host, new String[] {"Firma.sk", "example.org"}));
    }

    @ParameterizedTest
    @ValueSource(strings = {"localhost", "iwcm.interway.sk", "test.iway.sk", "otherfirma.sk", "firma.sk.example"})
    void rejectsLoginExceptionsAndPartialMatches(String host) {
        assertEquals(LicenseDomainMatch.NO_MATCH,
                InitServlet.checkLicenseDomain(host, new String[] {"", "firma.sk"}));
    }
}
