package sk.iway.iwcm;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import sk.iway.iwcm.system.multidomain.DomainRequestBeanScope;
import sk.iway.iwcm.test.BaseWebjetTest;

public class ConstantsTest extends BaseWebjetTest {

    @Test
    void readsGlobalValueWhenDomainHasItsOwnValue() {
        String key = "testGlobalString";
        String domain = "config-test.example";
        String domainKey = domain + "-" + key;
        boolean previousAliasSearch = Constants.isConstantsAliasSearch();
        try (DomainRequestBeanScope ignored = DomainRequestBeanScope.open(domain)) {
            Constants.setString(key, "shared");
            Constants.setString(domainKey, "local");
            Constants.setConstantsAliasSearch(true);
            assertEquals("local", Constants.getString(key));
            assertEquals("shared", Constants.getStringNoDomainAlias(key));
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
