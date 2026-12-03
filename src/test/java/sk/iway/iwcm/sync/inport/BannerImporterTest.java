package sk.iway.iwcm.sync.inport;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.List;
import java.util.Map;

import org.eclipse.persistence.jpa.JpaEntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import sk.iway.iwcm.Adminlog;
import sk.iway.iwcm.Cache;
import sk.iway.iwcm.PkeyGenerator;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.banner.model.BannerBean;
import sk.iway.iwcm.components.banner.model.BannerWebDocBean;
import sk.iway.iwcm.components.banner.model.BannerWebGroupBean;
import sk.iway.iwcm.i18n.Prop;
import sk.iway.iwcm.sync.export.Content;
import sk.iway.iwcm.system.jpa.AllowHtmlAttributeConverter;
import sk.iway.iwcm.system.jpa.AllowSafeHtmlAttributeConverter;
import sk.iway.iwcm.system.jpa.JpaTools;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.test.TemporaryJpaTables;

/** Exercises ZIP banner selection, persistence and comparison on connection-local MariaDB tables. */
class BannerImporterTest extends BaseWebjetTest {
    @Test
    void importsSelectedBannersWithNewLocalIds() throws Exception {
        try (var tables = TemporaryJpaTables.open(List.of("banner_banners", "banner_doc", "banner_gr"),
                    Map.of("eclipselink.session.customizer", "sk.iway.webjet.v9.JpaSessionCustomizer"),
                    BannerBean.class, BannerWebDocBean.class, BannerWebGroupBean.class,
                    AllowHtmlAttributeConverter.class, AllowSafeHtmlAttributeConverter.class);
             var manager = tables.createEntityManager();
             var jpa = mockStatic(JpaTools.class);
             var domain = mockStatic(CloudToolsForCore.class);
             var cache = mockStatic(Cache.class);
             var audit = mockStatic(Adminlog.class);
             var texts = mockStatic(Prop.class);
             var keys = mockStatic(PkeyGenerator.class)) {
            var jdbc = tables.jdbc();
            jdbc.execute("ALTER TABLE banner_doc MODIFY id INT NOT NULL AUTO_INCREMENT PRIMARY KEY");
            jdbc.execute("ALTER TABLE banner_gr MODIFY id INT NOT NULL AUTO_INCREMENT PRIMARY KEY");
            // Keep the production EclipseLink sequence, but allocate IDs without changing the site's key table.
            keys.when(() -> PkeyGenerator.getNextValue("banner_banners")).thenReturn(1001, 1002, 1003, 1004);
            jdbc.update("INSERT INTO banner_banners (banner_id, domain_id, banner_group, name) VALUES (123, 1, 'images', 'Image')");
            jdbc.update("INSERT INTO banner_doc (id, banner_id, doc_id) VALUES (33, 123, 7)");
            jdbc.update("INSERT INTO banner_gr (id, banner_id, group_id) VALUES (44, 123, 8)");
            jpa.when(JpaTools::getEclipseLinkEntityManager).thenReturn(manager.unwrap(JpaEntityManager.class));
            domain.when(CloudToolsForCore::getDomainId).thenReturn(83);
            cache.when(Cache::getInstance).thenReturn(mock(Cache.class));
            var request = new MockHttpServletRequest();
            var prop = mock(Prop.class);
            texts.when(() -> Prop.getInstance(request)).thenReturn(prop);
            texts.when(Prop::getInstance).thenReturn(prop);
            when(prop.getText("components.banner.error")).thenReturn("Save failed");
            request.setParameter("banner_options", "banner_0,banner_1,banner_2,");
            Content archive = new Content();
            archive.getBanners().add(imageBanner());
            archive.getBanners().add(banner(3, "campaign", "Investment 2"));
            archive.getBanners().add(banner(2, "campaign", "Investment"));
            archive.getBanners().add(banner(4, "campaign", "Skipped"));

            BannerImporter.importBanners(request, archive, new PrintWriter(new StringWriter()));
            manager.clear();
            assertEquals(List.of("Image", "Investment", "Investment 2"), jdbc.queryForList(
                    "SELECT name FROM banner_banners WHERE domain_id=83 ORDER BY name", String.class));
            assertEquals(3, jdbc.queryForObject("SELECT COUNT(DISTINCT banner_id) FROM banner_banners WHERE domain_id=83 AND banner_id>123", Integer.class));
            assertEquals(List.of(true, true, true, false), BannerImporter.getBanners(archive).stream().map(ContentBannerBean::isLocal).toList());
            assertEquals(1, jdbc.queryForObject("SELECT domain_id FROM banner_banners WHERE banner_id=123", Integer.class));

            Content retry = new Content();
            BannerBean invalid = banner(5, "images", "<Invalid>");
            invalid.setBannerType(null);
            retry.getBanners().add(invalid);
            BannerBean existing = imageBanner();
            existing.setPriority(40);
            retry.getBanners().add(existing);
            request.setParameter("banner_options", "banner_0,banner_1");
            var output = new StringWriter();
            BannerImporter.importBanners(request, retry, new PrintWriter(output));
            assertTrue(output.toString().contains("Save failed (images: &lt;Invalid&gt;)"));
            assertEquals(3, jdbc.queryForObject("SELECT COUNT(*) FROM banner_banners WHERE domain_id=83", Integer.class));
            assertEquals(40, jdbc.queryForObject("SELECT priority FROM banner_banners WHERE banner_id=1001 AND domain_id=83", Integer.class));
            assertEquals(List.of(123, 1001), jdbc.queryForList("SELECT banner_id FROM banner_doc WHERE doc_id=7 ORDER BY id", Integer.class));
            assertEquals(List.of(123, 1001), jdbc.queryForList("SELECT banner_id FROM banner_gr WHERE group_id=8 ORDER BY id", Integer.class));
            audit.verify(() -> Adminlog.add(Adminlog.TYPE_BANNER_CREATE, "Vytvoreny banner: Image", 1001, -1));
            audit.verify(() -> Adminlog.add(eq(Adminlog.TYPE_BANNER_CREATE), contains("<Invalid>"), anyInt(), anyInt()), never());
        }
    }

    private static BannerBean imageBanner() {
        BannerBean banner = banner(123, "images", "Image");
        var doc = new BannerWebDocBean();
        doc.setId(33L);
        doc.setDocId(7);
        doc.setBanner(banner);
        banner.setDocIds(List.of(doc));
        var group = new BannerWebGroupBean();
        group.setId(44L);
        group.setGroupId(8);
        group.setBanner(banner);
        banner.setGroupIds(List.of(group));
        return banner;
    }

    private static BannerBean banner(int id, String group, String name) {
        var banner = new BannerBean();
        banner.setBannerId(id);
        banner.setDomainId(1);
        banner.setBannerType(1);
        banner.setBannerGroup(group);
        banner.setName(name);
        return banner;
    }
}
