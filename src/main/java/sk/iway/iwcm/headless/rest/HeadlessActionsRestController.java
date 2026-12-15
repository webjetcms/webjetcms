package sk.iway.iwcm.headless.rest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import sk.iway.iwcm.Tools;
import sk.iway.iwcm.doc.SearchActionOutput;
import sk.iway.iwcm.doc.SearchDetails;
import sk.iway.iwcm.users.UsersDB;
import sk.iway.iwcm.headless.dto.SearchResultItem;
import sk.iway.iwcm.headless.dto.SearchResults;
import sk.iway.iwcm.headless.service.HeadlessSearchService;
import sk.iway.iwcm.rest.PublicRestError;

import java.util.ArrayList;
import java.util.List;

/**
 * Searches published pages for headless clients.
 */
@RestController
@RequestMapping({"/rest/v1/headless/actions", HeadlessPageRestController.COMPATIBILITY_PATH + "/actions"})
@Tag(name = "Headless Actions", description = "Search for headless clients")
public class HeadlessActionsRestController extends sk.iway.iwcm.rest.RestController {

    private final HeadlessSearchService headlessSearchService;

    @Autowired
    public HeadlessActionsRestController(HeadlessSearchService headlessSearchService) {
        this.headlessSearchService = headlessSearchService;
    }

    // ==================== Search Endpoints ====================

    /**
     * Search documents via the headless API.
     *
     * @param q         search query (required)
     * @param page      page number (default 0)
     * @param size      page size (default 20, max 100)
     * @param scope     optional scope filter
     * @param lng       optional language filter
     * @param httpRequest the HTTP request
     * @param response  the HTTP response
     * @return SearchResults with paged results
     */
    @GetMapping(value = "/search", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Search documents",
            description = "Searches documents through the headless API with pagination support.",
            responses = {
                    @ApiResponse(responseCode = "200", description = "Search results returned"),
                    @ApiResponse(responseCode = "400", description = "Invalid query")
            }
    )
    public ResponseEntity<SearchResults> search(
            @Parameter(required = true) @RequestParam(name = "q", required = true) String q,
            @Parameter(description = "Page number (0-based)") @RequestParam(name = "page", required = false, defaultValue = "0") int page,
            @Parameter(description = "Page size (default 20, max 100)") @RequestParam(name = "size", required = false, defaultValue = "20") int size,
            @Parameter(description = "Scope filter") @RequestParam(name = "scope", required = false) String scope,
            @Parameter(description = "Language filter") @RequestParam(name = "lng", required = false) String lng,
            HttpServletRequest httpRequest,
            HttpServletResponse response) {

        isIpAddressAllowed(httpRequest);
        // Validate query
        if (Tools.isEmpty(q)) {
            return createSearchErrorResponse(httpRequest, "Search query 'q' is required.");
        }

        // Validate page size
        if (size < 1) {
            size = 20;
        }
        if (size > 100) {
            size = 100;
        }

        // Build pageable
        Pageable pageable = PageRequest.of(page, size);

        // Execute search via service
        SearchActionOutput output = headlessSearchService.searchDocuments(
                q.trim(), pageable, scope, lng, UsersDB.getCurrentUser(httpRequest));

        // Build response
        SearchResults searchResults = new SearchResults();
        searchResults.setPage(page);
        searchResults.setSize(size);
        int total = Tools.getIntValue(output.getTotalResults());
        searchResults.setTotalElements(total);
        searchResults.setTotalPages((int) Math.ceil((double) total / size));

        List<SearchResultItem> items = new ArrayList<>();
        for (SearchDetails doc : output.getResults()) {
            SearchResultItem item = new SearchResultItem();
            item.setDocId(doc.getDocId());
            item.setTitle(doc.getTitle());
            item.setVirtualPath(doc.getVirtualPath());
            item.setPerex(doc.getPerexImage());

            // Extract snippet from doc_data
            String snippet = extractSnippet(doc.getData(), q);
            item.setSnippet(snippet);

            // Language is determined by the request parameter 'lng', not by the document

            items.add(item);
        }

        searchResults.setItems(items);

        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(searchResults);
    }

    // ==================== Helpers ====================

    private String extractSnippet(String data, String query) {
        if (Tools.isEmpty(data) || Tools.isEmpty(query)) {
            return "";
        }

        // Strip HTML tags for snippet extraction
        String text = data.replaceAll("<[^>]*>", " ").replaceAll("\\s+", " ").trim();

        String lowerText = text.toLowerCase();
        String lowerQuery = query.toLowerCase();

        int idx = lowerText.indexOf(lowerQuery);
        if (idx < 0) {
            // No match, return beginning
            return text.length() > 200 ? text.substring(0, 200) + "..." : text;
        }

        // Extract context around the query
        int start = Math.max(0, idx - 100);
        int end = Math.min(text.length(), idx + query.length() + 100);

        String snippet = text.substring(start, end);
        if (start > 0) {
            snippet = "..." + snippet;
        }
        if (end < text.length()) {
            snippet = snippet + "...";
        }

        return snippet;
    }

    private ResponseEntity<SearchResults> createSearchErrorResponse(HttpServletRequest request, String message) {
        SearchResults results = new SearchResults();
        results.setItems(new ArrayList<>());
        PublicRestError.describe(request, new JSONObject(results), 400, "SEARCH_QUERY_REQUIRED", message);
        return ResponseEntity.badRequest().body(results);
    }
}
