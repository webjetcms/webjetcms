package sk.iway.iwcm.update;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.Tools;
import sk.iway.iwcm.sync.ExportXmlReader;

/** Covers the HTTP response consumed by the update version and module readers. */
class UpdateMetadataTest {
    private static final String ROOT = "<java class='java.beans.XMLDecoder'>";

    @Test
    void usesConfiguredDownloadSettingsForTheMetadataConnection() throws IOException {
        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            constants.when(() -> Constants.getString("natUrlTranslate")).thenReturn("http://updates.invalid|http://mirror.invalid");
            constants.when(() -> Constants.getString("downloadUrlUserAgent")).thenReturn("WebJET Test");
            constants.when(Constants::getInstallName).thenReturn("cloud");
            var connection = Tools.openDownloadConnection("http://updates.invalid/getObject.do");
            try {
                assertEquals("http://mirror.invalid/getObject.do", connection.getURL().toString());
                assertEquals("WebJET Test", connection.getRequestProperty("User-Agent"));
                assertEquals(120_000, connection.getConnectTimeout());
                assertEquals(120_000, connection.getReadTimeout());
            } finally {
                connection.disconnect();
            }
        }
    }

    @Test
    void readsAndClosesBothMetadataResponses() throws IOException {
        String versions = ROOT + """
            <object class="java.util.ArrayList"><void method="add"><object class="sk.iway.updater.VersionBean">
              <void property="note"><string>Novšia verzia</string></void>
            </object></void></object></java>
            """;
        String modules = ROOT + """
            <object class="java.util.Hashtable"><void method="put">
              <string>cmp_gallery</string><string>Galéria</string>
            </void></object></java>
            """;
        var versionBody = spy(new ByteArrayInputStream(versions.getBytes(StandardCharsets.UTF_8)));
        var moduleBody = spy(new ByteArrayInputStream(modules.getBytes(Charset.forName("windows-1250"))));
        try (var tools = mockStatic(Tools.class, CALLS_REAL_METHODS)) {
            var versionResponse = respond(tools, "VersionList", versionBody);
            var moduleResponse = respond(tools, "ModList", moduleBody);
            when(moduleResponse.getHeaderField("Content-Type")).thenReturn("text/xml; charset=windows-1250");

            assertEquals("Novšia verzia", UpdateService.downloadVersions("sk").get(0).getNote());
            assertEquals(Map.of("cmp_gallery", "Galéria"), UpdateService.downloadModules("sk"));
            verify(versionBody).close();
            verify(moduleBody).close();
            verify(versionResponse).disconnect();
            verify(moduleResponse).disconnect();
        }
    }

    @Test
    void stopsReadingAnOversizedResponseWithoutContentLength() throws IOException {
        int limit = 1024 * 1024;
        String xml = ROOT + "<object class='java.util.Hashtable'/></java>" + " ".repeat(limit + 8192);
        byte[] bytes = xml.getBytes(StandardCharsets.UTF_8);
        var body = spy(new ByteArrayInputStream(bytes));
        try (var tools = mockStatic(Tools.class, CALLS_REAL_METHODS);
                var constants = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            constants.when(() -> Constants.getInt("xmlImportMaxSizeMB", 64)).thenReturn(1);
            var connection = respond(tools, "ModList", body);

            assertThrows(ExportXmlReader.SizeLimitExceededException.class, () -> UpdateService.downloadModules("sk"));
            assertEquals(limit + 1, bytes.length - body.available());
            verify(body).close();
            verify(connection).disconnect();
        }
    }

    private static HttpURLConnection respond(MockedStatic<Tools> tools, String type, ByteArrayInputStream body) throws IOException {
        var connection = mock(HttpURLConnection.class);
        tools.when(() -> Tools.openDownloadConnection(contains("&type=" + type + "&lng=sk&UTF8=true&JAR=")))
                .thenReturn(connection);
        when(connection.getInputStream()).thenReturn(body);
        when(connection.getContentLengthLong()).thenReturn(-1L);
        return connection;
    }
}
