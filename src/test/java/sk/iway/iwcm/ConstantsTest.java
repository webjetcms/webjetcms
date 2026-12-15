package sk.iway.iwcm;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import sk.iway.iwcm.system.multidomain.DomainRequestBeanScope;
import sk.iway.iwcm.test.BaseWebjetTest;

public class ConstantsTest extends BaseWebjetTest {

    @Test
    void readsGlobalValueWhenDomainHasItsOwnValue() {
        String key = "testNoDomainAlias";
        String domain = "config-test.example";
        String domainKey = domain + "-" + key;
        boolean previousAliasSearch = Constants.isConstantsAliasSearch();
        try (DomainRequestBeanScope ignored = DomainRequestBeanScope.open(domain)) {
            Constants.setString(key, "1536");
            Constants.setString(domainKey, "768");
            Constants.setConstantsAliasSearch(true);
            assertEquals("768", Constants.getString(key));
            assertEquals("1536", Constants.getStringNoDomainAlias(key));
            assertEquals(768, Constants.getInt(key));
            assertEquals(1536, Constants.getIntNoDomainAlias(key));
        } finally {
            Constants.setConstantsAliasSearch(previousAliasSearch);
            Constants.deleteConstant(domainKey);
            Constants.deleteConstant(key);
        }
    }

    @Test
    void testLoad() {
        loadConstantsFromDB();
        assertEquals("aceintegration", Constants.getInstallName());
        assertEquals("aceintegration", Constants.getString("installName"));
    }

}
