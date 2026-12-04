package sk.iway.iwcm.headless.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import sk.iway.iwcm.Identity;
import sk.iway.iwcm.common.CloudToolsForCore;
import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.SearchAction;
import sk.iway.iwcm.doc.SearchActionInput;
import sk.iway.iwcm.doc.SearchActionOutput;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Service for searching documents through the headless API.
 * Uses SearchAction.search() which handles fulltext indexing,
 * group filtering, language filtering, and pagination.
 */
@Service("HeadlessSearchService")
public class HeadlessSearchService {

    /** Searches as an anonymous visitor. */
    public Page<DocDetails> searchDocuments(String query, Pageable pageable, String scope, String lng) {
        return searchDocuments(query, pageable, scope, lng, null);
    }

    /**
     * Searches published, searchable pages the visitor can read on the current domain.
     * @param query search terms
     * @param pageable offset and size within the SQL matches
     * @param scope optional comma-separated root folder IDs
     * @param lng optional language
     * @param visitor current session identity, or null for anonymous access
     * @return the requested page with the full-text total before folder access filtering
     */
    public Page<DocDetails> searchDocuments(String query, Pageable pageable, String scope, String lng, Identity visitor) {
        if (pageable.getOffset() > Integer.MAX_VALUE) return Page.empty(pageable);

        SearchActionInput input = new SearchActionInput();
        input.setUser(visitor);
        input.setParameter("index", String.valueOf(pageable.getOffset()));
        input.setParameter("orderType2", "doc_id");
        input.setParameter("words", query);
        input.setParameter("perpage", String.valueOf(pageable.getPageSize()));
        String roots = scope == null || scope.isEmpty() ? String.valueOf(CloudToolsForCore.getDomainId()) : scope;
        if (!isScopeOnCurrentDomain(roots)) return Page.empty(pageable);
        input.setDomainName(CloudToolsForCore.getDomainName());
        input.setParameter("groupId", roots);
        if (lng != null && !lng.isEmpty()) {
            input.setParameter("lng", lng);
        }

        SearchActionOutput output = SearchAction.search(input);
        if (output.getTotalResults() == null) return Page.empty(pageable);
        return new SearchPage<>(new ArrayList<>(output.getResults()), pageable, output.getTotalResults());
    }

    /** PageImpl normally reduces the total when the last page is short. Access filtering can shorten any page. */
    private static class SearchPage<T> extends PageImpl<T> {
        private final long sqlTotal;

        SearchPage(List<T> content, Pageable pageable, long sqlTotal) {
            super(content, pageable, sqlTotal);
            this.sqlTotal = sqlTotal;
        }

        @Override
        public long getTotalElements() {
            return sqlTotal;
        }

        @Override
        public int getTotalPages() {
            return (int) Math.ceil((double) sqlTotal / getSize());
        }

        @Override
        public <U> Page<U> map(Function<? super T, ? extends U> converter) {
            return new SearchPage<>(getConvertedContent(converter), getPageable(), sqlTotal);
        }
    }

    private boolean isScopeOnCurrentDomain(String scope) {
        String[] groupIds = scope.split(",");
        for (String groupId : groupIds) {
            try {
                if (HeadlessNavigationService.isGroupOnCurrentDomain(Integer.parseInt(groupId.trim())) == false) {
                    return false;
                }
            } catch (NumberFormatException e) {
                return false;
            }
        }
        return true;
    }
}
