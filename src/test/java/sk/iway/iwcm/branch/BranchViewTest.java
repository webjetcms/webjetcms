package sk.iway.iwcm.branch;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.nio.file.*;
import java.sql.*;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import sk.iway.iwcm.*;
import sk.iway.iwcm.components.menu.MenuULLI;
import sk.iway.iwcm.doc.*;
import sk.iway.iwcm.editor.service.WebpagesService;
import sk.iway.iwcm.stat.BrowserDetector;

/** Real DB-backed effective content and unchanged MenuULLI renderer checks. */
@EnabledIfEnvironmentVariable(named="WEBJET_P03_DB",matches="true")
class BranchViewTest extends BranchJpaTest {
    private static final String DOMAIN="p03-menu.example";
    private final List<Long> branches=new ArrayList<>();
    private final Map<String,String> configuration=new LinkedHashMap<>();
    private final List<Integer> docs=new ArrayList<>(), groups=new ArrayList<>();
    private BranchContext a,b;
    private int root,section,page,child;
    private final BranchStore store=new BranchStore();

    @BeforeEach void fixture() throws Exception {
        try (Connection connection=DBPool.getConnection()) {
            assertEquals("webjet_p01",connection.getCatalog());
            assertTrue(connection.getMetaData().getURL().contains(":33316/"));
        }
        for(String key:List.of("enableStaticFilesExternalDir","branchesEnabled","branchStorageRoot","multiDomainEnabled","templatesUseRecursiveSystemFolder")) configuration.put(key,Constants.getString(key));
        Constants.setBoolean("branchesEnabled",true); Constants.setBoolean("enableStaticFilesExternalDir",true);
        Files.createDirectories(Path.of("/tmp/webjet-p02-private")); Constants.setString("branchStorageRoot","/tmp/webjet-p02-private");
        Constants.setBoolean("multiDomainEnabled",true); Constants.setBoolean("templatesUseRecursiveSystemFolder",false);
        root=liveGroup("Menu root",0,"p03-menu"); section=liveGroup("Original section",root,"original");
        page=liveDoc("Root page",root,"/p03-menu/",10); child=liveDoc("Original page",section,"/p03-menu/original/",20);
        try(Connection connection=DBPool.getConnection();Statement statement=connection.createStatement()) {
            statement.executeUpdate("UPDATE `groups` SET default_doc_id="+page+" WHERE group_id="+root);
            statement.executeUpdate("UPDATE `groups` SET default_doc_id="+child+" WHERE group_id="+section);
        }
        a=branch("P03 menu A"); b=branch("P03 menu B");
        work(a,BranchType.GROUP,section,Map.of("group_name","Changed section","navbar","Changed navigation","url_dir_name","changed"),false);
        work(a,BranchType.DOCUMENT,child,Map.of("title","Changed page","navbar","Changed page","data","<p>WORK body</p>","html_data","WORK perex","virtual_path","/p03-menu/changed/"),false);
        work(b,BranchType.DOCUMENT,child,Map.of("title","Second branch","navbar","Second branch","virtual_path","/p03-menu/second/"),false);
    }

    @AfterEach void cleanup() throws Exception {
        try(Connection connection=DBPool.getConnection();Statement statement=connection.createStatement()) {
            for(long id:branches) for(String table:List.of("branch_files","branch_media","branch_documents","branch_groups","branches"))
                statement.executeUpdate("DELETE FROM "+table+" WHERE "+(table.equals("branches")?"id":"branch_id")+"="+id);
            for(int id:docs) statement.executeUpdate("DELETE FROM documents WHERE doc_id="+id);
            for(int id:groups) statement.executeUpdate("DELETE FROM `groups` WHERE group_id="+id);
        } finally { configuration.forEach(Constants::setString); }
    }

    @Test void isolatedDetailUrlTreeAndRealMenu() throws Exception {
        in(a,request->{
            assertEquals("Changed page",DocDB.getInstance().getDoc(child).getTitle());
            assertEquals("Changed section",GroupsDB.getInstance().getGroup(section).getGroupName());
            assertTrue(GroupsDB.getInstance().getGroup(section).getNavbar().contains("/p03-menu/changed/"));
            assertEquals(child,DocDB.getInstance().getVirtualPathDocId("/p03-menu/changed/",DOMAIN));
            assertEquals(-1,DocDB.getInstance().getVirtualPathDocId("/p03-menu/original/",DOMAIN));
            assertEquals("/p03-menu/changed/",DocDB.getInstance().getDocLink(child));
            assertEquals("p03-menu.example",DocDB.getDomain("transport.admin.example",request));
            request.setAttribute("docDetails",DocDB.getInstance().getDoc(child));
            request.setAttribute("ulLiOpenAllItems","true");
            for(String classes:List.of("full","basic","bootstrap","none")) {
                String html=MenuULLI.doTree(root,-1,0,classes,"p03-menu",request);
                assertTrue(html.contains("Changed navigation"),html); assertTrue(html.contains("/p03-menu/changed/"),html);
                if("full".equals(classes)) assertTrue(html.contains("menuULDirOpen group"+section),html);
            }
            assertEquals(Integer.toString(root),request.getAttribute("!ROOT_GROUP_ID!"));
            assertEquals("",MenuULLI.doTree(Integer.MAX_VALUE,-1,0,request));
            assertNull(request.getAttribute("!ROOT_GROUP_ID!"));
            assertTrue(MenuULLI.doTree(0,-1,0,request).contains("Changed navigation"));
            return null;
        });
        in(b,request->{ assertEquals("Second branch",DocDB.getInstance().getDoc(child).getTitle()); return null; });
        try(Connection connection=DBPool.getConnection()) {
            assertEquals("Original page",BranchStore.readLive(connection,BranchType.DOCUMENT,child).orElseThrow().get("title"));
        }
    }

    /** The legacy API returns the page's virtual URL even when the working link points to an external site. */
    @Test void legacyPageUrlKeepsVirtualPathForExternalLink() throws Exception {
        String externalUrl = "https://example.org/campaign";
        work(a, BranchType.DOCUMENT, child, Map.of("external_link", externalUrl), false);
        DocDB.getInstance(true);

        in(preview(a), request -> {
            assertEquals("/p03-menu/changed/", DocDB.getURLFromDocId(child, request));
            assertEquals("/p03-menu/changed/", DocDB.getURLFromDocId(child, null));
            assertEquals(externalUrl, DocDB.getInstance().getDocLink(child));
            return null;
        });
        in(BranchContext.live(DOMAIN, 1), request -> {
            assertEquals("/p03-menu/original/", DocDB.getURLFromDocId(child, request));
            assertEquals("/p03-menu/original/", DocDB.getURLFromDocId(child, null));
            assertEquals("/showdoc.do?docid=2147483647", DocDB.getURLFromDocId(Integer.MAX_VALUE, request));
            return null;
        });
    }

    @Test void newDefaultMoveDeleteAndHiddenRoot() throws Exception {
        Map<String,Object> folder=new LinkedHashMap<>(BranchGroupMapper.initialValues(1,DOMAIN));
        folder.put("group_name","Added section");folder.put("navbar","Added navigation");folder.put("parent_group_id",root);folder.put("url_dir_name","added");
        Map<String,Object> saved=store.create(a,BranchType.GROUP,folder); int added=((Number)saved.get("group_id")).intValue();
        Map<String,Object> doc=new LinkedHashMap<>(BranchDocumentMapper.initialValues(1,1,Instant.now(),false));
        doc.put("title","New default");doc.put("navbar","New default");doc.put("group_id",added);doc.put("available",true);doc.put("show_in_menu",true);doc.put("virtual_path","/p03-menu/added/");
        Map<String,Object> created=store.create(a,BranchType.DOCUMENT,doc);int newId=((Number)created.get("doc_id")).intValue();
        Map<String,Object> changed=new LinkedHashMap<>(saved);changed.put("default_doc_id",newId);
        store.put(a,BranchType.GROUP,added,changed,BranchStore.snapshot(BranchType.GROUP,saved).hash(),false);
        Map<String,Object> sectionRow;
        try(Connection connection=DBPool.getConnection()){sectionRow=BranchStore.readWork(connection,a.branchId(),BranchType.GROUP,section).orElseThrow();}
        changed=new LinkedHashMap<>(sectionRow);changed.put("parent_group_id",added);
        store.put(a,BranchType.GROUP,section,changed,BranchStore.snapshot(BranchType.GROUP,sectionRow).hash(),false);
        in(a,request->{
            request.setAttribute("docDetails",DocDB.getInstance().getDoc(child));request.setAttribute("ulLiOpenAllItems","true");
            String html=MenuULLI.doTree(root,-1,0,"full",null,request);
            var tree=org.jsoup.Jsoup.parse(html);var addedItem=tree.selectFirst("li.group"+added);
            assertNotNull(addedItem,html);assertNotNull(addedItem.selectFirst("li.group"+section),html);
            assertTrue(addedItem.html().contains("/p03-menu/added/"),html);
            assertTrue(html.contains("menuULDirOpen group"+added),html);
            return null;
        });
        work(a,BranchType.DOCUMENT,child,Map.of(),true);
        in(a,request->{ assertNull(DocDB.getInstance().getDoc(child));assertEquals(-1,BranchReadService.docIdFromUrl("/p03-menu/changed/"));return null;});
    }

    @Test void previewDecisionLiveWorkNoopAndStaleChoice() throws Exception {
        setChoice(a,child,"LIVE");
        in(preview(a),request->{ assertEquals("Original page",DocDB.getInstance().getDoc(child).getTitle());return null;});
        in(a,request->{ assertEquals("Original page",DocDB.getInstance().getDoc(child).getTitle());return null;});
        setChoice(a,child,"WORK");
        in(preview(a),request->{ assertEquals("Changed page",DocDB.getInstance().getDoc(child).getTitle());return null;});
        try(Connection connection=DBPool.getConnection();PreparedStatement statement=connection.prepareStatement("UPDATE documents SET title='LIVE changed' WHERE doc_id=?")) {statement.setInt(1,child);statement.executeUpdate();}
        assertThrows(BranchDecision.StaleChoiceException.class,()->in(preview(a),request->{BranchView.current();return null;}));
    }

    @Test void rootDepthForceVisibilityAndVariables() throws Exception {
        work(a,BranchType.GROUP,section,Map.of("menu_type",GroupDetails.MENU_TYPE_HIDDEN),false);
        int item=liveDoc("Visible child",section,"/p03-menu/visible.html",30);
        liveGroup("Visible subfolder",section,"nested");
        in(a,request->{
            request.setAttribute("docDetails",DocDB.getInstance().getDoc(item));
            request.setAttribute("ulLiOpenAllItems","true");
            assertFalse(MenuULLI.doTree(root,-1,0,request).contains("Changed navigation"));
            String explicit=MenuULLI.doTree(section,-1,0,request);
            assertTrue(explicit.contains("Visible subfolder"),explicit);
            assertEquals(Integer.toString(section),request.getAttribute("!ROOT_GROUP_ID!"));
            request.setAttribute("includePageParams","onlyFolders=true");
            assertFalse(MenuULLI.doTree(section,-1,0,request).contains("Visible child"));
            request.setAttribute("includePageParams","menuIncludePerex=true");
            request.setAttribute("ulLiForceDocid",Integer.toString(Integer.MAX_VALUE));
            assertEquals("",MenuULLI.doTree(0,-1,0,request));
            assertNull(request.getAttribute("!ROOT_GROUP_ID!"));
            request.removeAttribute("ulLiForceDocid");
            request.setAttribute("ulLiSkipMenuGeneration","true");
            assertEquals("",MenuULLI.doTree(section,-1,0,request));
            assertEquals(Integer.toString(section),request.getAttribute("!ROOT_GROUP_ID!"));
            assertNull(request.getAttribute("ulLiSkipMenuGeneration"));
            return null;
        });
        work(a,BranchType.GROUP,section,Map.of("menu_type",GroupDetails.MENU_TYPE_NORMAL),false);
        in(a,request->{
            request.setAttribute("docDetails",DocDB.getInstance().getDoc(item));request.setAttribute("ulLiOpenAllItems","true");
            assertTrue(MenuULLI.doTree(0,-1,1,request).contains("Visible child"));
            assertEquals("",MenuULLI.doTree(0,-1,99,request));
            assertFalse(MenuULLI.doTree(root,1,0,request).contains("Visible child"));
            request.setAttribute("includePageParams","onlyFolders=true");
            assertFalse(MenuULLI.doTree(root,-1,0,request).contains("Visible child"));
            return null;
        });
    }

    @Test void perexFullHtmlAvailabilityProtectionAndSitemap() throws Exception {
        int extra=liveDoc("Protected item",section,"/p03-menu/protected.html",30);
        work(a,BranchType.DOCUMENT,extra,Map.of("password_protected",",999999,","logged_show_in_menu",false),false);
        in(a,request->{
            request.setAttribute("docDetails",DocDB.getInstance().getDoc(child));request.setAttribute("ulLiOpenAllItems","true");
            String perex=MenuULLI.doTree(root,-1,0,request);
            assertTrue(perex.contains("WORK perex"),perex);
            assertTrue(perex.contains("Protected item"),perex);assertTrue(perex.contains("protected"),perex);
            request.setAttribute("includePageParams","menuInfoDirName=Changed navigation");
            String info=MenuULLI.doTree(root,-1,0,request);
            assertTrue(info.contains("WORK body"),info);assertFalse(info.contains("LIVE body"),info);
            Identity user=new Identity();user.setUserId(1);user.setValid(true);request.getSession().setAttribute(Constants.USER_KEY,user);
            request.setAttribute("includePageParams","menuIncludePerex=true");
            assertFalse(MenuULLI.doTree(root,-1,0,request).contains("Protected item"));
            request.getSession().setAttribute("menuDisabledGroup"+section,"true");
            assertFalse(MenuULLI.doTree(root,-1,0,request).contains("Changed navigation"));
            return null;
        });
        work(a,BranchType.DOCUMENT,child,Map.of("available",false),false);
        in(a,request->{request.setAttribute("docDetails",DocDB.getInstance().getDoc(page));request.setAttribute("ulLiOpenAllItems","true");assertFalse(MenuULLI.doTree(root,-1,0,request).contains("Changed navigation"));return null;});
        work(a,BranchType.DOCUMENT,child,Map.of("available",true),false);
        work(a,BranchType.DOCUMENT,extra,Map.of("show_in_sitemap",false,"show_in_menu",true),false);
        in(a,request->{
            request.setAttribute("docDetails",DocDB.getInstance().getDoc(child));request.setAttribute("ulLiOpenAllItems","true");
            assertTrue(MenuULLI.doTree(root,-1,0,request).contains("Protected item"));
            assertFalse(MenuULLI.doTree(root,-1,0,"full",null,-1,true,request).contains("Protected item"));
            return null;
        });
    }

    @Test void equalVersionsUseLiveAndDeletedDefaultHasNoLink() throws Exception {
        try(Connection connection=DBPool.getConnection()) {
            Map<String,Object> live=BranchStore.readLive(connection,BranchType.DOCUMENT,child).orElseThrow();
            work(a,BranchType.DOCUMENT,child,live,false);
        }
        in(preview(a),request->{
            assertFalse(BranchView.current().usesWork(BranchType.DOCUMENT,Integer.toString(child)));
            request.setAttribute("docDetails",DocDB.getInstance().getDoc(child));request.setAttribute("ulLiOpenAllItems","true");
            request.setAttribute("includePageParams","menuInfoDirName=Changed navigation");
            String html=MenuULLI.doTree(root,-1,0,request);assertTrue(html.contains("LIVE body"),html);return null;
        });
        work(a,BranchType.DOCUMENT,child,Map.of("title","Equal work","navbar","Equal work"),false);
        try(Connection connection=DBPool.getConnection()) {
            Map<String,Object> row=BranchStore.readWork(connection,a.branchId(),BranchType.DOCUMENT,child).orElseThrow();
            try(PreparedStatement statement=connection.prepareStatement("UPDATE documents SET title=?,navbar=? WHERE doc_id=?")) {
                statement.setObject(1,row.get("title"));statement.setObject(2,row.get("navbar"));statement.setInt(3,child);statement.executeUpdate();
            }
        }
        in(preview(a),request->{assertEquals("Equal work",DocDB.getInstance().getDoc(child).getTitle());assertFalse(BranchView.current().usesWork(BranchType.DOCUMENT,Integer.toString(child)));return null;});
        work(a,BranchType.DOCUMENT,child,Map.of(),true);
        in(a,request->{request.setAttribute("docDetails",DocDB.getInstance().getDoc(page));request.setAttribute("ulLiOpenAllItems","true");String html=MenuULLI.doTree(root,-1,0,request);assertFalse(html.contains("Changed navigation"),html);return null;});
    }

    @Test void refusesProductionWritersAndOrphanCycle() throws Exception {
        in(a,request->{
            assertNull(GroupsDB.getInstance().getTrashGroup());
            assertThrows(IllegalStateException.class,()->DocDB.saveDoc(DocDB.getInstance().getDoc(child)));
            assertThrows(IllegalStateException.class,()->DocDB.deleteDoc(child,request));
            assertThrows(IllegalStateException.class,()->GroupsDB.getInstance().save(GroupsDB.getInstance().getGroup(section)));
            assertThrows(IllegalStateException.class,()->GroupsDB.getInstance().getCreateGroup("/P03-missing-system-fixture"));
            assertThrows(IllegalStateException.class,()->GroupsDB.getInstance().getCreateGroup("foreign.example:/System/Missing"));
            assertEquals(DOMAIN,SetCharacterEncodingFilter.getCurrentRequestBean().getDomain());
            return null;
        });
        work(a,BranchType.GROUP,root,Map.of("parent_group_id",section),false);
        assertThrows(IllegalStateException.class,()->in(a,request->{BranchView.current();return null;}));
    }

    @Test void legacySqlListsCountAndPagingUseEffectiveSource() throws Exception {
        int extra=liveDoc("Extra article",section,"/p03-menu/extra.html",30);
        work(a,BranchType.DOCUMENT,extra,Map.of("title","Moved outside filter","group_id",root),false);
        Map<String,Object> doc=new LinkedHashMap<>(BranchDocumentMapper.initialValues(1,1,Instant.now(),false));
        doc.put("title","New article");doc.put("navbar","New article");doc.put("group_id",section);doc.put("available",true);doc.put("html_data","New perex");doc.put("sort_priority",10);doc.put("virtual_path","/p03-menu/new.html");
        Map<String,Object> created=store.create(a,BranchType.DOCUMENT,doc);int id=((Number)created.get("doc_id")).intValue();
        in(a,request->{
            request.setAttribute("docDetails",DocDB.getInstance().getDoc(child));request.setAttribute("includePageParams","paging=true,noData=true");
            request.addParameter("docid",Integer.toString(child));
            int total=DocDB.getInstance().getDocPerex(Integer.toString(section),DocDB.ORDER_PRIORITY,true,DocDB.PUBLISH_ALL,1,"p03LegacyDocs","p03LegacyPager",request);
            assertEquals(2,total);
            List<?> first=(List<?>)request.getAttribute("p03LegacyDocs");assertEquals(1,first.size());
            assertEquals(id,((DocDetails)first.get(0)).getDocId());
            request.setParameter("page","2");
            assertEquals(2,DocDB.getInstance().getDocPerex(Integer.toString(section),DocDB.ORDER_PRIORITY,true,DocDB.PUBLISH_ALL,1,"p03LegacyDocs","p03LegacyPager",request));
            List<?> second=(List<?>)request.getAttribute("p03LegacyDocs");assertEquals(1,second.size());assertEquals(child,((DocDetails)second.get(0)).getDocId());
            assertEquals(2,DocDB.getInstance().getDocCountInGroup(section));
            // Exercise timestamp binds after the effective source's parameters, in both list and count.
            for (int publishType : List.of(DocDB.PUBLISH_NEW,DocDB.PUBLISH_OLD,DocDB.PUBLISH_NEXT)) {
                int expected=publishType==DocDB.PUBLISH_NEW?2:0;
                assertEquals(expected,DocDB.getInstance().getDocPerex(Integer.toString(section),DocDB.ORDER_PRIORITY,true,publishType,1,"p03LegacyDocs","p03LegacyPager",request));
                assertEquals(expected>0?1:0,((List<?>)request.getAttribute("p03LegacyDocs")).size());
            }
            request.setParameter("datum","01.01.2020");
            assertEquals(0,DocDB.getInstance().getDocPerex(Integer.toString(section),DocDB.ORDER_PRIORITY,true,DocDB.PUBLISH_ALL,1,"p03LegacyDocs","p03LegacyPager",request));
            assertTrue(((List<?>)request.getAttribute("p03LegacyDocs")).isEmpty());
            return null;
        });
    }

    @Test void detectsLiveTrashAncestorsWithoutCreatingSystemFolders() throws Exception {
        int system=liveGroup("System",root,"system");
        String trashPath=sk.iway.iwcm.i18n.Prop.getInstance(Constants.getString("defaultLanguage")).getText("config.trash_dir");
        int trash=liveGroup(trashPath.substring(trashPath.lastIndexOf('/')+1),system,"trash");
        try(Connection connection=DBPool.getConnection();PreparedStatement statement=connection.prepareStatement("UPDATE `groups` SET parent_group_id=? WHERE group_id=?")) {
            statement.setInt(1,trash);statement.setInt(2,section);statement.executeUpdate();
        }
        in(preview(a),request->{
            assertTrue(BranchView.current().hasConflicts());
            assertEquals("Changed page",DocDB.getInstance().getDoc(child).getTitle());
            request.setAttribute("docDetails",DocDB.getInstance().getDoc(child));request.setAttribute("ulLiOpenAllItems","true");
            assertTrue(MenuULLI.doTree(root,-1,0,request).contains("Changed navigation"));return null;
        });
    }

    @Test void inheritedLiveProjectionKeepsFullHtmlAndMetadataOmitsIt() throws Exception {
        int inherited=liveDoc("Inherited article",section,"/old/inherited.html",50);
        int generated=liveDoc("Generated article",section,"/unique-generated-2.html",60);
        try(Connection connection=DBPool.getConnection();PreparedStatement statement=connection.prepareStatement("UPDATE documents SET generate_url_from_title=1 WHERE doc_id=?")) {
            statement.setInt(1,generated);statement.executeUpdate();
        }
        in(b,request->{assertEquals("/unique-generated-2.html",DocDB.getInstance().getDocLink(generated));return null;});
        try(Connection connection=DBPool.getConnection();PreparedStatement statement=connection.prepareStatement("UPDATE documents SET url_inherit_group=1,editor_virtual_path='inherited.html' WHERE doc_id=?")) {
            statement.setInt(1,inherited);statement.executeUpdate();
        }
        in(a,request->{
            DocDetails full=DocDB.getInstance().getDoc(inherited);
            assertEquals("<p>LIVE body</p>",full.getData());
            assertTrue(full.getVirtualPath().contains("changed"),full.getVirtualPath());
            assertFalse(BranchView.current().usesWork(BranchType.DOCUMENT,Integer.toString(inherited)));
            assertEquals(sk.iway.iwcm.editor.service.WebpagesService.DATA_NOT_LOADED,DocDB.getInstance().getBasicDocDetails(inherited,false).getData());
            assertTrue(BranchView.current().documents(true).stream().allMatch(doc->sk.iway.iwcm.editor.service.WebpagesService.DATA_NOT_LOADED.equals(doc.getData())));
            assertEquals(inherited,BranchReadService.docIdFromUrl(full.getVirtualPath()));
            return null;
        });
    }

    /** Shared template slots and the document cache must read the selected version in either request order. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void templateFragmentsStayInTheirView(boolean previewFirst) throws Exception {
        TemplateDetails template = new TemplateDetails();
        template.setHeaderDocId(child);
        template.setFooterDocId(child);
        template.setMenuDocId(child);
        template.setRightMenuDocId(child);
        template.setObjectADocId(child);
        template.setObjectBDocId(child);
        template.setObjectCDocId(child);
        template.setObjectDDocId(child);

        DocDB.getInstance(true);
        BranchContext main = BranchContext.live(DOMAIN, 1);
        BranchContext work = preview(a);
        for (BranchContext context : previewFirst ? List.of(work, main, work) : List.of(main, work, main)) {
            String expected = context.isBranch() ? "<p>WORK body</p>" : "<p>LIVE body</p>";
            in(context, request -> {
                List<String> fragments = List.of(template.getHeaderDocData(), template.getFooterDocData(),
                    template.getMenuDocData(), template.getRightMenuDocData(), template.getObjectADocData(),
                    template.getObjectBDocData(), template.getObjectCDocData(), template.getObjectDDocData());
                assertEquals(Collections.nCopies(8, expected), fragments);
                assertEquals(expected, DocDB.getInstance().getDocAndAddToCacheIfNot(child).getData());
                assertEquals(expected, DocDB.getInstance().getDoc(child).getData());
                return null;
            });
        }
    }

    /** Both the local and language-specific template overrides render the body of the selected working page. */
    @ParameterizedTest
    @ValueSource(strings = {"", "EN"})
    void rendersSelectedLocalMenuBody(String language) throws Exception {
        String title = language.isEmpty() ? "Root page" : language + " Root page";
        work(a, BranchType.DOCUMENT, child, Map.of("title", title), false);
        in(preview(a), request -> {
            request.setAttribute("group_lng", language);
            var localPages = WebpagesService.getBasicDocDetailsByGroupRecursive(section, false);
            org.springframework.test.util.ReflectionTestUtils.invokeMethod(ShowDoc.class, "setRequestDocData",
                "doc_menu", page, "Default menu", localPages, request);
            assertEquals("<p>WORK body</p>", request.getAttribute("doc_menu"));
            assertEquals(child, request.getAttribute("doc_menu-docId="));
            return null;
        });
    }

    /** A generated device template can be shared, including when its first reader previews a changed menu. */
    @Test void deviceTemplateResolvesItsMenuInEachView() throws Exception {
        int phonePage = liveDoc("Original page device=phone", section, "/p03-menu/phone.html", 30);
        try (var connection = DBPool.getConnection(); var update = connection.prepareStatement("UPDATE documents SET data=? WHERE doc_id=?")) {
            update.setString(1, "Phone MAIN");
            update.setInt(2, phonePage);
            update.executeUpdate();
        }
        work(a, BranchType.DOCUMENT, phonePage, Map.of("title", "Changed page device=phone", "data", "Phone WORK"), false);
        DocDB.getInstance(true);
        TemplateDetails original = new TemplateDetails();
        original.setTempName("autotest device " + child);
        original.setMenuDocId(child);
        TemplatesDB templates = mock(TemplatesDB.class, CALLS_REAL_METHODS);
        org.springframework.test.util.ReflectionTestUtils.setField(templates, "temps", new ArrayList<>(List.of(original)));
        BrowserDetector phone = mock(BrowserDetector.class);
        when(phone.getBrowserDeviceType()).thenReturn("phone");
        TemplateDetails device = in(preview(a), request -> {
            TemplateDetails generated = templates.getTemplate(original, phone);
            assertEquals("Phone WORK", generated.getMenuDocData());
            return generated;
        });
        in(BranchContext.live(DOMAIN, 1), request -> {
            assertSame(device, templates.getTemplate(original, phone));
            assertEquals("Phone MAIN", device.getMenuDocData());
            return null;
        });
        in(preview(a), request -> { assertEquals("Phone WORK", device.getMenuDocData()); return null; });
    }

    /** Unassigned stored pages keep their distinct MAIN URLs. The first new page can still take the folder URL. */
    @Test void storedAndNewPagesInFolderWithoutDefault() throws Exception {
        int folder = liveGroup("Legacy", root, "legacy");
        int contact = liveDoc("Kontakt", folder, "", 10);
        int prices = liveDoc("Cennik", folder, "", 20);
        String base = "/p03-menu/legacy/";
        GroupsDB.getInstance(true);
        DocDB.getInstance(true);
        Map<String,Object> fields = new LinkedHashMap<>(BranchDocumentMapper.initialValues(1, 1, Instant.now(), false));
        fields.putAll(Map.of("group_id", folder, "title", "New page", "navbar", "New page", "available", true));
        int fresh = ((Number)store.create(a, BranchType.DOCUMENT, fields).get("doc_id")).intValue();
        for (BranchContext context : List.of(BranchContext.live(DOMAIN, 1), preview(a))) {
            in(context, request -> {
                assertEquals(contact, DocDB.getDocIdFromURL(base + "kontakt.html", DOMAIN));
                assertEquals(prices, DocDB.getDocIdFromURL(base + "cennik.html", DOMAIN));
                if (context.isBranch()) {
                    assertEquals(base + "kontakt.html", DocDB.getInstance().getDocLink(contact));
                    assertEquals(base + "cennik.html", DocDB.getInstance().getDoc(prices).getVirtualPath());
                    assertEquals(fresh, DocDB.getDocIdFromURL(base, DOMAIN));
                }
                return null;
            });
        }
        work(a, BranchType.GROUP, folder, Map.of("url_dir_name", "archive"), false);
        in(preview(a), request -> {
            assertEquals(contact, DocDB.getDocIdFromURL("/p03-menu/archive/kontakt.html", DOMAIN));
            assertEquals(prices, DocDB.getDocIdFromURL("/p03-menu/archive/cennik.html", DOMAIN));
            return null;
        });
    }

    /** Customer document mapping can use the completed working tree while the URL index is loading. */
    @Test void customerDocumentMapperReadsWorkingTreeDuringLoad() throws Exception {
        in(preview(a), request -> {
            AtomicBoolean mapping = new AtomicBoolean();
            AtomicInteger mapped = new AtomicInteger();
            try (var custom = mockStatic(DataAccessHelper.class, CALLS_REAL_METHODS)) {
                custom.when(() -> DataAccessHelper.docLoadData(any(ResultSet.class), any(DocDetails.class)))
                    .thenAnswer(call -> {
                        call.callRealMethod();
                        DocDetails doc = call.getArgument(1);
                        if (doc.getDocId() != child) return null;
                        assertFalse(mapping.getAndSet(true), "Mapping re-entered while resolving the working tree");
                        try {
                            GroupsDB tree = GroupsDB.getInstance();
                            assertEquals("Changed section", tree.getGroup(section).getGroupName());
                            try (var main = BranchContexts.live(request, DOMAIN, 1)) {
                                assertEquals("Original section", GroupsDB.getInstance().getGroup(section).getGroupName());
                            }
                            assertSame(tree, GroupsDB.getInstance());
                            mapped.incrementAndGet();
                        } finally {
                            mapping.set(false);
                        }
                        return null;
                    });
                assertEquals(child, DocDB.getDocIdFromURL("/p03-menu/changed/", DOMAIN));
                assertTrue(mapped.get() > 0);
            }
            return null;
        });
    }

    private void setChoice(BranchContext context,int id,String source) throws Exception {
        try(Connection connection=DBPool.getConnection()) {
            Map<String,Object> work=BranchStore.readWork(connection,context.branchId(),BranchType.DOCUMENT,id).orElseThrow();
            Map<String,Object> live=BranchStore.readLive(connection,BranchType.DOCUMENT,id).orElseThrow();
            try(PreparedStatement statement=connection.prepareStatement("UPDATE branch_documents SET resolved_choice=?,resolved_live_hash=?,resolved_work_hash=? WHERE branch_id=? AND doc_id=?")) {
                statement.setString(1,source);statement.setString(2,BranchStore.snapshot(BranchType.DOCUMENT,live).hash());statement.setString(3,BranchStore.snapshot(BranchType.DOCUMENT,work).hash());statement.setLong(4,context.branchId());statement.setInt(5,id);statement.executeUpdate();
            }
        }
    }
    private int liveGroup(String name,int parent,String url) throws Exception {
        try(Connection connection=DBPool.getConnection()) {
            connection.setAutoCommit(false);int id=BranchStore.reserveNative(connection,BranchType.GROUP);
            Map<String,Object> row=new LinkedHashMap<>(BranchGroupMapper.initialValues(id,DOMAIN));row.put("group_name",name);row.put("navbar",name);row.put("parent_group_id",parent);row.put("url_dir_name",url);
            BranchRowWriter.insertGroupWithId(connection,BranchContext.live(DOMAIN,1),row);connection.commit();groups.add(id);return id;
        }
    }
    private int liveDoc(String title,int group,String url,int priority) throws Exception {
        try(Connection connection=DBPool.getConnection()) {
            connection.setAutoCommit(false);int id=BranchStore.reserveNative(connection,BranchType.DOCUMENT);
            Map<String,Object> row=new LinkedHashMap<>(BranchDocumentMapper.initialValues(id,1,Instant.now(),false));row.put("title",title);row.put("navbar",title);row.put("group_id",group);row.put("virtual_path",url);row.put("available",true);row.put("show_in_menu",true);row.put("sort_priority",priority);row.put("html_data","LIVE perex");row.put("data","<p>LIVE body</p>");
            BranchRowWriter.insertDocumentWithId(connection,BranchContext.live(DOMAIN,1),row);connection.commit();docs.add(id);return id;
        }
    }
    private BranchContext branch(String name) {var row=createBranch(BranchTestDomains.ensure(DOMAIN),name,"P03 render fixture",1);branches.add(row.getId());return new BranchContext(row.getId(),DOMAIN,1,BranchContext.Mode.ADMIN);}
    private static BranchContext preview(BranchContext context){return new BranchContext(context.branchId(),context.domainName(),context.userId(),BranchContext.Mode.PREVIEW);}
    private void work(BranchContext context,BranchType type,int id,Map<String,Object> changes,boolean delete) throws Exception {
        try(Connection connection=DBPool.getConnection()) {
            Map<String,Object> before=BranchStore.readWork(connection,context.branchId(),type,id).orElseGet(()->{try{return BranchStore.readLive(connection,type,id).orElseThrow();}catch(SQLException ex){throw new IllegalStateException(ex);}});
            Map<String,Object> after=new LinkedHashMap<>(before);after.putAll(changes);
            store.put(context,type,id,after,BranchStore.snapshot(type,before).hash(),delete);
        }
    }
    private <T>T in(BranchContext context,Call<T> call) throws Exception {
        MockHttpServletRequest request=new MockHttpServletRequest(Constants.getServletContext());
        request.setAttribute("includePageParams","menuIncludePerex=true");
        RequestBean bean=new RequestBean();bean.setDomain(DOMAIN);
        try(var mock=mockStatic(SetCharacterEncodingFilter.class)) {
            mock.when(SetCharacterEncodingFilter::getCurrentRequestBean).thenReturn(bean);
            mock.when(SetCharacterEncodingFilter::getEncoding).thenReturn("UTF-8");
            try(var scope=BranchContexts.open(request,context)){return call.run(request);}
        }
    }
    @FunctionalInterface private interface Call<T>{T run(MockHttpServletRequest request)throws Exception;}
}
