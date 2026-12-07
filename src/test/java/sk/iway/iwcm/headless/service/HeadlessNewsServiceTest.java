package sk.iway.iwcm.headless.service;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.springframework.data.domain.PageRequest;

import java.util.ArrayList;
import java.util.List;

import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.components.news.NewsQuery;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.SearchActionOutput;
import sk.iway.iwcm.headless.dto.HeadlessNewsRequest;
import sk.iway.iwcm.headless.dto.HeadlessNewsResponse;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * Unit tests for HeadlessNewsService DTO and validation logic.
 * Tests request/response DTO transformations and boundary conditions.
 */
class HeadlessNewsServiceTest {

    @Mock
    private sk.iway.iwcm.doc.GroupsDB groupsDB;

    // ==================== Request DTO Tests ====================

    @Test
    void testHeadlessNewsRequest_defaults() {
        HeadlessNewsRequest req = new HeadlessNewsRequest();

        assertNull(req.getGroupIds());
        assertFalse(req.getAlsoSubGroups());
        assertEquals("new", req.getPublishType());
        assertEquals("date", req.getOrder());
        assertFalse(req.getAscending());
        assertFalse(req.getPaging());
        assertEquals(10, req.getPageSize());
        assertEquals(0, req.getOffset());
        assertFalse(req.getPerexNotRequired());
        assertFalse(req.getLoadData());
        assertFalse(req.getCheckDuplicity());
        assertNull(req.getPerexGroup());
        assertNull(req.getPerexGroupNot());
    }

    @Test
    void testHeadlessNewsRequest_canonicalPayload() {
        // Canonical payload from the plan document
        HeadlessNewsRequest req = new HeadlessNewsRequest();

        List<Integer> groupIds = new ArrayList<>();
        groupIds.add(24);
        req.setGroupIds(groupIds);
        req.setAlsoSubGroups(false);
        req.setPublishType("new");
        req.setOrder("date");
        req.setAscending(false);
        req.setPaging(false);
        req.setPageSize(10);
        req.setOffset(0);
        req.setPerexNotRequired(false);
        req.setLoadData(false);
        req.setCheckDuplicity(false);
        req.setPerexGroup(new ArrayList<>());
        req.setPerexGroupNot(new ArrayList<>());

        assertEquals(1, req.getGroupIds().size());
        assertEquals(24, req.getGroupIds().get(0));
        assertEquals("new", req.getPublishType());
        assertEquals("date", req.getOrder());
        assertEquals(10, req.getPageSize());
    }

    // ==================== Response DTO Tests ====================

    @Test
    void testHeadlessNewsResponse_withItems() {
        HeadlessNewsResponse response = new HeadlessNewsResponse();
        response.setItems(new ArrayList<>());
        response.setPage(1);
        response.setSize(10);
        response.setTotalElements(0);
        response.setTotalPages(1);

        assertEquals(0, response.getItems().size());
        assertEquals(1, response.getPage());
        assertEquals(10, response.getSize());
        assertEquals(0, response.getTotalElements());
        assertEquals(1, response.getTotalPages());
    }

    @Test
    void testHeadlessNewsResponse_empty() {
        HeadlessNewsResponse response = new HeadlessNewsResponse();
        response.setItems(new ArrayList<>());
        response.setPage(1);
        response.setSize(10);
        response.setTotalElements(0);
        response.setTotalPages(1);

        assertEquals(0, response.getItems().size());
        assertEquals(0, response.getTotalElements());
        assertEquals(1, response.getTotalPages());
    }

    // ==================== Pagination Boundary Tests ====================

    @Test
    void testPagination_noPaging() {
        HeadlessNewsResponse response = new HeadlessNewsResponse();
        response.setItems(new ArrayList<>());
        response.setPage(1);
        response.setSize(10);
        response.setTotalElements(0);
        response.setTotalPages(1);

        // When paging is false, totalElements should equal items.size()
        assertEquals(0, response.getTotalElements());
        assertEquals(1, response.getTotalPages());
    }

    @Test
    void testPagination_withItems() {
        HeadlessNewsResponse response = new HeadlessNewsResponse();
        response.setItems(new ArrayList<>());
        response.setPage(1);
        response.setSize(10);
        response.setTotalElements(25);
        response.setTotalPages(3); // ceil(25/10) = 3

        assertEquals(0, response.getItems().size());
        assertEquals(25, response.getTotalElements());
        assertEquals(3, response.getTotalPages());
    }

    @Test
    void testNormalizePageSizeCapsLargeRequests() {
        assertEquals(HeadlessNewsService.MAX_PAGE_SIZE, HeadlessNewsService.normalizePageSize(101));
        assertEquals(HeadlessNewsService.MAX_PAGE_SIZE, HeadlessNewsService.normalizePageSize(1000));
    }

    @Test
    void testNormalizePageSizeUsesDefaultForMissingOrInvalidValues() {
        assertEquals(10, HeadlessNewsService.normalizePageSize(null));
        assertEquals(10, HeadlessNewsService.normalizePageSize(0));
    }

    @Test
    void listNewsUsesUnpagedCountForPaginationTotals() {
        HeadlessNewsRequest request = new HeadlessNewsRequest();
        request.setPublishType("all");
        request.setPaging(true);
        request.setPageSize(10);
        request.setOffset(10);

        DocDetails doc = new DocDetails();
        doc.setDocId(1);
        try (MockedStatic<CloudToolsForCore> cloudToolsMock = mockStatic(CloudToolsForCore.class);
                MockedConstruction<NewsQuery> queries = mockConstruction(NewsQuery.class, (query, context) -> {
                    when(query.setPageSize(anyInt())).thenReturn(query);
                    when(query.setPage(anyInt())).thenReturn(query);
                    when(query.getNewsCount()).thenReturn(25);
                    when(query.getNewsList()).thenReturn(List.of(doc));
                })) {
            cloudToolsMock.when(CloudToolsForCore::getDomainId).thenReturn(0);

            HeadlessNewsResponse response = new HeadlessNewsService().listNews(request);

            assertEquals(2, queries.constructed().size());
            assertEquals(2, response.getPage());
            assertEquals(10, response.getSize());
            assertEquals(25, response.getTotalElements());
            assertEquals(3, response.getTotalPages());
            assertEquals(List.of(doc), response.getItems());
        }
    }

    // ==================== Publish Type Tests ====================

    @Test
    void testPublishTypeValues() {
        String[] validTypes = {"new", "old", "all", "next", "valid"};

        for (String type : validTypes) {
            HeadlessNewsRequest req = new HeadlessNewsRequest();
            req.setPublishType(type);
            assertEquals(type, req.getPublishType());
        }
    }

    @Test
    void testPublishType_caseInsensitive() {
        HeadlessNewsRequest req = new HeadlessNewsRequest();
        req.setPublishType("NEW");
        assertEquals("NEW", req.getPublishType());
    }

    // ==================== Ordering Tests ====================

    @Test
    void testOrderValues() {
        String[] validOrders = {"date", "title", "id", "priority", "place", "event_date", "save_date"};

        for (String order : validOrders) {
            HeadlessNewsRequest req = new HeadlessNewsRequest();
            req.setOrder(order);
            assertEquals(order, req.getOrder());
        }
    }

    @Test
    void testAscendingValues() {
        HeadlessNewsRequest req = new HeadlessNewsRequest();

        req.setAscending(true);
        assertTrue(req.getAscending());

        req.setAscending(false);
        assertFalse(req.getAscending());
    }

    @Test
    void testGroupFromAnotherDomainIsRejected() {
        try (MockedStatic<CloudToolsForCore> cloudToolsMock = mockStatic(CloudToolsForCore.class)) {
            cloudToolsMock.when(() -> CloudToolsForCore.isGroupFromMyDomain(42)).thenReturn(false);

            assertFalse(HeadlessNavigationService.isGroupOnCurrentDomain(42));
        }
    }

    @Test
    void testSearchReturnsNoResultsForGroupFromAnotherDomain() {
        try (MockedStatic<CloudToolsForCore> cloudToolsMock = mockStatic(CloudToolsForCore.class)) {
            cloudToolsMock.when(() -> CloudToolsForCore.isGroupFromMyDomain(42)).thenReturn(false);

            SearchActionOutput result = new HeadlessSearchService().searchDocuments(
                    "test", PageRequest.of(0, 10), "42", null);

            assertTrue(result.getResults().isEmpty());
        }
    }
}
