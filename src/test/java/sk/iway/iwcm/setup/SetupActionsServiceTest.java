package sk.iway.iwcm.setup;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SetupActionsServiceTest {

    @Test
    void onlyPrefillsNonSecretDatabaseParameters() {
        assertEquals(
            "currentSchema=webjet_cms",
            SetupActionsService.getSafeDbParameters(
                "org.postgresql.Driver",
                "password=secret&currentSchema=webjet_cms&accessToken=hidden"
            )
        );
        assertEquals(
            "encoding=utf-8",
            SetupActionsService.getSafeDbParameters(
                "net.sourceforge.jtds.jdbc.Driver",
                "password=secret;encoding=utf-8"
            )
        );
        assertEquals(
            "",
            SetupActionsService.getSafeDbParameters(
                "org.mariadb.jdbc.Driver",
                "password=secret&sslKeyStorePassword=hidden"
            )
        );
    }
}
