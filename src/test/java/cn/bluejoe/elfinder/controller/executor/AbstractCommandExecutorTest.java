package cn.bluejoe.elfinder.controller.executor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import cn.bluejoe.elfinder.controller.executors.OpenCommandExecutor;
import gnu.trove.TIntObjectHashMap;
import sk.iway.iwcm.Constants;
import sk.iway.iwcm.RequestBean;
import sk.iway.iwcm.SetCharacterEncodingFilter;
import sk.iway.iwcm.doc.DocDB;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.GroupDetails;
import sk.iway.iwcm.doc.GroupsDB;
import sk.iway.iwcm.system.elfinder.IwcmDocGroupFsVolume;
import sk.iway.iwcm.system.elfinder.IwcmFsVolume;

class AbstractCommandExecutorTest {

    @ParameterizedTest
    @ValueSource(strings = {"/doc:123", "/group:456"})
    void publicLinkUsesThePageDomainAndKeepsTheEditorPathRelative(String path) throws Exception {
        var request = new MockHttpServletRequest();
        request.setServerName("admin.autotest.example");
        request.setSecure(true);
        request.getSession().setAttribute("preview.editorDomainName", "www.autotest.example");
        var context = new RequestBean();
        context.setRequest(request);

        var page = new DocDetails();
        page.setDocId(123);
        page.setVirtualPath("/kontakt/");
        page.setFieldT("www.autotest.example");
        var cache = new TIntObjectHashMap<DocDetails>();
        cache.put(page.getDocId(), page);
        var documents = mock(DocDB.class, CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(documents, "basicAllDocsTable", cache);
        var group = new GroupDetails();
        group.setDefaultDocId(page.getDocId());
        var groups = mock(GroupsDB.class);
        when(groups.getGroup(456)).thenReturn(group);

        var item = mock(FsItemEx.class);
        when(item.getPath()).thenReturn(path);
        when(item.getVolume()).thenReturn(new IwcmDocGroupFsVolume("Pages"));
        when(item.getVolumeId()).thenReturn(IwcmDocGroupFsVolume.VOLUME_ID);
        when(item.getMimeType()).thenReturn(path.startsWith("/doc:") ? "text/html" : "directory");
        when(item.getParent()).thenReturn(mock(FsItemEx.class));

        try (var config = mockStatic(Constants.class); var docs = mockStatic(DocDB.class);
             var folders = mockStatic(GroupsDB.class); var filter = mockStatic(SetCharacterEncodingFilter.class)) {
            config.when(() -> Constants.getInt("linkType")).thenReturn(Constants.LINK_TYPE_HTML);
            filter.when(SetCharacterEncodingFilter::getCurrentRequestBean).thenReturn(context);
            docs.when(DocDB::getInstance).thenReturn(documents);
            docs.when(() -> DocDB.getDomain(request)).thenCallRealMethod();
            docs.when(() -> DocDB.getDomain(request.getServerName(), request)).thenCallRealMethod();
            folders.when(GroupsDB::getInstance).thenReturn(groups);

            var info = new OpenCommandExecutor().getFsItemInfo(request, item);
            assertEquals(path, info.get("url"));
            assertEquals("/kontakt/", info.get("virtualPath"));
            assertEquals("https://www.autotest.example/kontakt/", info.get("publicUrl"));
        }
    }

    @Test
    void disablesOnlyUploadForPageGroupsAndRestoresItForFileFolders() {
        AbstractCommandExecutor executor = new OpenCommandExecutor();
        MockHttpServletRequest request = new MockHttpServletRequest();
        FsItemEx cwd = mock(FsItemEx.class);

        when(cwd.getVolume()).thenReturn(new IwcmDocGroupFsVolume("Pages"));
        assertArrayEquals(new String[]{"upload"}, (String[]) executor.getOptions(request, cwd).get("disabled"));

        when(cwd.getVolume()).thenReturn(mock(IwcmFsVolume.class));
        assertArrayEquals(new String[0], (String[]) executor.getOptions(request, cwd).get("disabled"));
    }
}
