package sk.iway.iwcm.sync;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mockStatic;

import java.awt.Dimension;
import java.beans.Transient;
import java.beans.XMLEncoder;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipFile;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import sk.iway.iwcm.Constants;
import sk.iway.iwcm.components.banner.model.BannerBean;
import sk.iway.iwcm.components.file_archiv.FileArchivatorBean;
import sk.iway.iwcm.components.monitoring.jpa.ExecutionEntry;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.DocEditorFields;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.PerexGroupBean;
import sk.iway.iwcm.doc.TemplateDetails;
import sk.iway.iwcm.editor.DocNoteBean;
import sk.iway.iwcm.gallery.GalleryDimension;
import sk.iway.iwcm.sync.export.Content;
import sk.iway.iwcm.system.ConfDetails;
import sk.iway.iwcm.system.UpdateDBBean;
import sk.iway.iwcm.update.VersionBean;
import sk.iway.iwcm.users.UserGroupDetails;
import sk.iway.spirit.model.Media;

/** Covers archived WebJET exports and rejects input outside the expected data format. */
class ExportXmlReaderTest {
    private static final Path FIXTURES = Path.of("src/test/webapp/tests");
    private static final String LOGO = "/templates/aceintegration/jet/assets/images/logo-jet.png";
    private static final String ROOT = "<java version='17' class='java.beans.XMLDecoder'>";

    @ParameterizedTest
    @CsvSource({
        "export, 73362, <p>This is SECOND page</p>, '', 4557, 10878",
        "test_import_perex, 108577, <p>&nbsp;</p>, 1256, 11087, 554"
    })
    void readsAllPartsOfArchivedPageExports(String archive, int firstDocId, String html, String perex,
            int firstMediaId, int secondMediaId) throws IOException {
        try (ZipFile zip = new ZipFile(FIXTURES.resolve("webpages/demo.webjetcms.sk-" + archive + ".zip").toFile())) {
            List<DocDetails> docs = readList(zip, "docs.xml", DocDetails.class);
            assertEquals(firstDocId, docs.get(0).getDocId());
            assertEquals(html, docs.get(0).getData());
            assertEquals(perex, docs.get(0).getPerexGroupIdsString());
            GroupDetails group = readList(zip, "groups.xml", GroupDetails.class).get(0);
            assertEquals(group.getGroupId(), docs.get(0).getGroupId());
            assertEquals(-1, group.getNewPageDocIdTemplate());
            try (InputStream input = zip.getInputStream(zip.getEntry("content.xml"))) {
                Content content = ExportXmlReader.read(input, Content.class);
                assertEquals(List.of(LOGO), content.getDocFiles().get(firstDocId));
                assertEquals("0000_logo-jet.png", content.getFiles().get(0).getZipPath());
                assertEquals(9607L, content.getFiles().get(0).getSize());
            }

            List<TemplateDetails> templates = readList(zip, "temps.xml", TemplateDetails.class);
            TemplateDetails restricted = templates.stream().filter(t -> t.getTempId() == 5).findFirst().orElseThrow();
            assertEquals("25,27", restricted.getAvailableGroups());
            assertEquals("ďalšia perex skupina", readList(zip, "perexgroups.xml", PerexGroupBean.class)
                    .get(0).getPerexGroupName(null));
            assertFalse(readList(zip, "usergroups.xml", UserGroupDetails.class).get(0).getUserGroupName().isBlank());
            assertEquals(1918, readList(zip, "notes.xml", DocNoteBean.class).get(0).getDocId());

            List<Media> media = readList(zip, "media.xml", Media.class);
            Media first = media.stream().filter(m -> m.getMediaId() == firstMediaId).findFirst().orElseThrow();
            Media second = media.stream().filter(m -> m.getMediaId() == secondMediaId).findFirst().orElseThrow();
            assertSame(first.getGroups().get(0), second.getGroups().get(0));
        }
    }

    @Test
    void restoresUserGroupApprovalFromASharedBooleanGetterValue() throws IOException {
        String export = ROOT + """
            <object class="java.util.ArrayList">
              <void method="add">
                <object class="sk.iway.iwcm.users.UserGroupDetails">
                  <void id="Boolean0" method="isAllowUserEdit"/>
                  <void property="requireApprove"><object idref="Boolean0"/></void>
                </object>
              </void>
              <void method="add">
                <object class="sk.iway.iwcm.users.UserGroupDetails">
                  <void property="requireApprove"><object idref="Boolean0"/></void>
                </object>
              </void>
            </object></java>
            """;
        List<UserGroupDetails> groups = ExportXmlReader.readList(xml(export), UserGroupDetails.class);
        assertEquals(2, groups.size());
        assertFalse(groups.get(0).isRequireApprove());
        assertFalse(groups.get(1).isRequireApprove());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "<void id='flag' method='isMissing'/>",
        "<void id='flag' method='isallowUserEdit'/>",
        "<void id='flag' method='getUserGroupId'/>",
        "<void id='flag' method='isAllowUserEdit'><boolean>true</boolean></void>",
        "<void method='isAllowUserEdit'/>",
        "<void id='flag' method='isAllowUserEdit' property='allowUserEdit'/>"
    })
    void rejectsInvalidBooleanGetterReferences(String reference) {
        String export = ROOT + "<object class='sk.iway.iwcm.users.UserGroupDetails'>" + reference + "</object></java>";
        assertThrows(IOException.class, () -> ExportXmlReader.read(xml(export), UserGroupDetails.class));
    }

    @Test
    void readsEmptySchedulerListsFromArchivedFolder() throws IOException {
        String export = ROOT + """
            <object class="java.util.ArrayList">
              <void method="add">
                <object class="sk.iway.iwcm.doc.GroupDetails">
                  <void property="editorFields">
                    <object class="sk.iway.iwcm.doc.GroupEditorField">
                      <void property="groupSchedulerChangeHistory"><object class="java.util.ArrayList"/></void>
                      <void property="groupSchedulerPlannedChanges"><object class="java.util.ArrayList"/></void>
                    </object>
                  </void>
                  <void property="groupId"><int>42</int></void>
                </object>
              </void>
            </object></java>
            """;
        List<GroupDetails> groups = ExportXmlReader.readList(xml(export), GroupDetails.class);
        assertEquals(1, groups.size());
        GroupDetails group = groups.get(0);
        assertEquals(42, group.getGroupId());
        assertEquals(List.of(), group.getEditorFields().getGroupSchedulerChangeHistory());
        assertEquals(List.of(), group.getEditorFields().getGroupSchedulerPlannedChanges());
    }

    @Test
    void restoresTheFoldersDefaultPageIdThroughTheImportSetter() throws IOException {
        String export = ROOT + """
            <object class="sk.iway.iwcm.doc.GroupDetails">
              <void property="navbar"><string>Products</string></void>
              <void property="defaultDocId"><int>42</int></void>
              <void property="defaultDocId" id="pageId"/>
              <void property="logonPageDocId"><object idref="pageId"/></void>
            </object></java>
            """;
        var group = ExportXmlReader.read(xml(export), GroupDetails.class);
        assertEquals(42, group.getDefaultDocId());
        assertEquals(42, group.getLogonPageDocId());
        var property = ExportXmlBeans.property(GroupDetails.class, "defaultDocId");
        assertEquals("setDefaultDocIdNoNavbar", property.getWriteMethod().getName());
        assertThrows(IOException.class, () -> ExportXmlBeans.property(GroupDetails.class, "defaultDocIdNoNavbar"));
        assertNull(ExportXmlBeans.property(GroupDetails.class, "navbar").getReadMethod());
    }

    @Test
    void discoversPairedDataPropertiesAndHonoursAccessorExclusions() throws IOException {
        var automatic = ExportXmlBeans.propertiesFor(TransferExample.class);
        assertEquals(Set.of("caption", "legacyCaption", "count", "computed"), automatic.keySet());
        assertNull(automatic.get("caption").getReadMethod());
        assertEquals("getCount", automatic.get("count").getReadMethod().getName());
        assertNull(automatic.get("computed").getReadMethod());
        assertNull(ExportXmlBeans.find(TransferExample.class.getName()));

        var bean = new TransferExample();
        bean.setCaption("Caption");
        bean.setLegacyCaption("Old caption");
        String export = new String(encode(bean).readAllBytes(), StandardCharsets.UTF_8);
        assertTrue(export.contains("property=\"caption\""));
        assertFalse(export.contains("legacyCaption"));
    }

    @Test
    void keepsEditorStylesInJsonAndOutOfPageBackups() throws IOException {
        var fields = new DocEditorFields();
        fields.setStyleComboList(List.of(Map.of("name", "Lead")));
        var json = new tools.jackson.databind.ObjectMapper().valueToTree(fields);
        assertEquals("Lead", json.at("/styleComboList/0/name").asString());
        String backup = new String(encode(fields).readAllBytes(), StandardCharsets.UTF_8);
        assertFalse(backup.contains("styleComboList"));
        assertThrows(IOException.class, () -> ExportXmlBeans.property(DocEditorFields.class, "styleComboList"));
    }

    /** Exercises exclusions for each accessor without registering a test bean for XML import. */
    public static class TransferExample {
        private String caption;
        private String legacyCaption;
        private int count;

        public String getCaption() { return caption; }
        public void setCaption(String caption) { this.caption = caption; }

        @Transient
        public String getLegacyCaption() { return legacyCaption; }
        public void setLegacyCaption(String caption) { this.legacyCaption = caption; }

        public String getIgnored() { throw new AssertionError("Transient getter was called"); }
        @Transient
        public void setIgnored(String ignored) {}

        public int getCount() { return count; }
        public void setCount(int count) { this.count = count; }

        @XmlImportIgnore
        public int getComputed() { return count + 1; }
        public void setComputed(int value) { this.count = value - 1; }

        public String getLocalName() { return ""; }
        @XmlImportIgnore
        public void setLocalName(String name) {}

        public List<Object> getUntypedValues() { return null; }
        public void setUntypedValues(List<Object> values) {}
    }

    @Test
    void readsConfigurationAndFileArchiveExports() throws IOException {
        try (InputStream input = Files.newInputStream(FIXTURES.resolve("admin/autotest-configuration.XML"))) {
            var settings = ExportXmlReader.readList(input, ConfDetails.class);
            assertEquals(1, settings.size());
            assertEquals("autotestConfigImport", settings.get(0).getName());
            assertEquals("autotest preview value", settings.get(0).getValue());
            assertEquals(1714045334000L, settings.get(0).getDateChanged().getTime());
        }
        try (ZipFile zip = new ZipFile(FIXTURES.resolve("apps/file-archive/docs/rollback_import.zip").toFile())) {
            var files = readList(zip, "file_archiv_export_objects.xml", FileArchivatorBean.class);
            assertEquals(5, files.size());
            assertEquals("archive_file_test.pdf", files.get(0).getFileName());
            assertEquals(419147L, files.get(0).getFileSize());
        }
    }

    @ParameterizedTest
    @CsvSource({"autoupdate.xml, 18.5.2004, remote_host", "autoupdate-webjet9.xml, 20.04.2020, gallery_dimension"})
    void readsShippedMigrationData(String file, String date, String column) throws IOException {
        try (InputStream input = Files.newInputStream(Path.of("src/main/webapp/WEB-INF/sql", file))) {
            UpdateDBBean first = ExportXmlReader.readList(input, UpdateDBBean.class).get(0);
            assertEquals(date, first.getDate());
            assertTrue(first.getMysql().contains(column));
        }
    }

    @Test
    void readsDimensionsControlCharactersAndTimestampPrecisionWrittenByTheJdk() throws IOException {
        Content content = new Content();
        Content.GalleryInfo info = new Content.GalleryInfo();
        GalleryDimension gallery = new GalleryDimension();
        gallery.setGalleryName("Album\f2026");
        Timestamp time = Timestamp.valueOf("2026-03-16 12:10:00.123456789");
        gallery.setGalleryDate(time);
        info.setInfo(gallery);
        info.setDim(new Dimension(320, 240));
        content.getGalleryInfos().add(info);

        Content.GalleryInfo restored = ExportXmlReader.read(encode(content), Content.class).getGalleryInfos().get(0);
        assertEquals(new Dimension(320, 240), restored.getDim());
        assertEquals("Album\f2026", restored.getInfo().getGalleryName());
        assertEquals(time, restored.getInfo().getGalleryDate());
    }

    @Test
    void acceptsOnlyStringKeysAndValuesInUpdateMaps() throws IOException {
        var strings = new Hashtable<>(Map.of("file", "changes.xml"));
        assertEquals(strings, ExportXmlReader.readStringMap(encode(strings)));
        var numbers = new Hashtable<>(Map.of("file", 123));
        assertThrows(IOException.class, () -> ExportXmlReader.readStringMap(encode(numbers)));
    }

    @Test
    void distinguishesLegacyMediaQueryFailureFromAnExplicitEmptyList() throws IOException {
        assertNull(ExportXmlReader.readMediaManifest(encode(java.util.Collections.emptyList())));
        assertEquals(List.of(), ExportXmlReader.readMediaManifest(encode(new java.util.ArrayList<>())));
        assertTrue(ExportXmlReader.readList(encode(java.util.Collections.emptyList()), Media.class).isEmpty());
    }

    @Test
    void restoresTheBannerReferencedByItsGroupAssignment() throws IOException {
        String export = ROOT + """
            <object class="sk.iway.iwcm.components.banner.model.BannerBean" id="banner">
              <void property="groupIds">
                <object class="java.util.ArrayList">
                  <void method="add">
                    <object class="sk.iway.iwcm.components.banner.model.BannerWebGroupBean">
                      <void property="groupId"><int>42</int></void>
                      <void property="banner"><object idref="banner"/></void>
                    </object>
                  </void>
                </object>
              </void>
            </object></java>
            """;
        BannerBean banner = ExportXmlReader.read(xml(export), BannerBean.class);
        assertEquals(42, banner.getGroupIds().get(0).getGroupId());
        assertSame(banner, banner.getGroupIds().get(0).getBanner());
    }

    @Test
    void mapsHistoricalTypeNamesOnlyInClassAttributes() throws IOException {
        String oldVersion = "sk.iway.updater.VersionBean";
        String oldEntry = "sk.iway.iwcm.system.monitoring.ExecutionEntry";
        String archivedList = ROOT + """
                <object class='java.util.ArrayList'><void method='add'><object class='%1$s'>
                  <void property='%2$s'><string>%1$s</string></void>
                </object></void></object></java>
                """;
        var versions = ExportXmlReader.readList(xml(archivedList.formatted(oldVersion, "note")), VersionBean.class);
        assertEquals(oldVersion, versions.get(0).getNote());
        var entries = ExportXmlReader.readList(xml(archivedList.formatted(oldEntry, "whatWasExecuted")), ExecutionEntry.class);
        assertEquals(oldEntry, entries.get(0).getName());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "<void method='add'><object idref='missing'/></void>",
        "<void method='add'><string id='same'>a</string></void><void method='add'><string id='same'>b</string></void>"
    })
    void rejectsUndeclaredReferencesAndDuplicateIdentifiers(String entries) {
        String document = ROOT + "<object class='java.util.ArrayList'>" + entries + "</object></java>";
        assertThrows(IOException.class, () -> ExportXmlReader.readList(xml(document), String.class));
    }

    @Test
    void rejectsExcessiveArrayLengthsBeforeAllocating() {
        String document = ROOT + "<array class='java.lang.String' length='1000001'/></java>";
        assertThrows(IOException.class, () -> ExportXmlReader.read(xml(document), String[].class));
    }

    @Test
    void distinguishesXmlSizeLimitFromInvalidXml() throws IOException {
        String prefix = ROOT + "<string>";
        String suffix = "</string></java>";
        String value = "a".repeat(1024 * 1024 - prefix.length() - suffix.length());
        String atLimit = prefix + value + suffix;
        String oneByteOver = atLimit + " ";
        String truncatedAtLimit = prefix + value + "a".repeat(100_000) + suffix;

        try (var constants = mockStatic(Constants.class, CALLS_REAL_METHODS)) {
            constants.when(() -> Constants.getInt("xmlImportMaxSizeMB", 64)).thenReturn(1);

            assertEquals(value, ExportXmlReader.read(xml(atLimit), String.class));
            for (String oversized : List.of(oneByteOver, truncatedAtLimit)) {
                var failure = assertThrows(ExportXmlReader.SizeLimitExceededException.class,
                        () -> ExportXmlReader.read(xml(oversized), String.class));
                assertEquals(1, failure.getLimitMiB());
            }
            assertThrowsExactly(IOException.class, () -> ExportXmlReader.read(xml(prefix), String.class));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "<object class = 'java.awt.&#80;oint'/>",
        "<object class='sk.iway.iwcm.sync.export.Content' extra='unexpected'/>",
        "<object class='sk.iway.iwcm.sync.export.Content'><void property='missing'><int>1</int></void></object>",
        "<object class='sk.iway.iwcm.sync.export.Content'><void method='toString'/></object>",
        "<object class='sk.iway.iwcm.sync.export.Content'><void property='files'><void method='add'>"
                + "<object class='sk.iway.iwcm.doc.DocDetails'/></void></void></object>",
        "<object class='sk.iway.iwcm.sync.export.Content'/><string>extra</string>"
    })
    void rejectsValuesOutsideTheContentSchema(String body) {
        assertThrows(IOException.class, () -> ExportXmlReader.read(xml(ROOT + body + "</java>"), Content.class));
    }

    @Test
    void rejectsDoctypeEvenWithoutAnExternalEntity() {
        String document = "<!DOCTYPE java>" + ROOT + "<object class='sk.iway.iwcm.sync.export.Content'/></java>";
        assertThrows(IOException.class, () -> ExportXmlReader.read(xml(document), Content.class));
    }

    private static <T> List<T> readList(ZipFile zip, String entry, Class<T> type) throws IOException {
        try (InputStream input = zip.getInputStream(zip.getEntry(entry))) {
            return ExportXmlReader.readList(input, type);
        }
    }

    private static InputStream encode(Object value) {
        var output = new ByteArrayOutputStream();
        try (var encoder = new XMLEncoder(output)) {
            encoder.setExceptionListener(e -> { throw new AssertionError(e); });
            encoder.writeObject(value);
        }
        return new ByteArrayInputStream(output.toByteArray());
    }

    private static InputStream xml(String document) {
        return new ByteArrayInputStream(document.getBytes(StandardCharsets.UTF_8));
    }
}
