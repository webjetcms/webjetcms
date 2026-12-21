package sk.iway.iwcm.editor.approve;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;

import sk.iway.iwcm.doc.DocDetails;
import sk.iway.iwcm.doc.DocHistory;
import sk.iway.iwcm.doc.DocHistoryRepository;
import sk.iway.iwcm.system.jpa.AllowHtmlAttributeConverter;
import sk.iway.iwcm.system.jpa.AllowSafeHtmlAttributeConverterWithSave;
import sk.iway.iwcm.system.jpa.CommaSeparatedIntegersConverter;
import sk.iway.iwcm.system.jpa.PageTitleAttributeConverter;
import sk.iway.iwcm.system.jpa.XssAttributeConverter;
import sk.iway.iwcm.test.BaseWebjetTest;
import sk.iway.iwcm.test.TemporaryJpaTables;
import sk.iway.iwcm.users.jpa.UserBasicDtoConverter;

/**
 * Tests competing approval decisions on the same pending revision.
 * Spring Data validates every query in {@link DocHistoryRepository} at startup, so the fixture
 * also maps {@link DocDetails} for the Trash lookup even though only history rows change here.
 */
class DocApprovalIntegrationTest extends BaseWebjetTest {
    /** A stale decision can neither overwrite the first rejection nor remove the decided revision. */
    @Test
    void onlyOnePendingRejectionWins() throws Exception {
        try (var tables = TemporaryJpaTables.open(List.of("documents", "documents_history"), DocDetails.class, DocHistory.class,
                PageTitleAttributeConverter.class, XssAttributeConverter.class, AllowHtmlAttributeConverter.class, AllowSafeHtmlAttributeConverterWithSave.class,
                CommaSeparatedIntegersConverter.class, UserBasicDtoConverter.class);
                var manager = tables.createEntityManager()) {
            tables.jdbc().update("""
                INSERT INTO documents_history (history_id, doc_id, group_id, awaiting_approve, is_delete, data, data_asc, navbar)
                VALUES (7, 101, 11, ',42,84,', 1, 'Content', 'Content', 'Page')
                """);
            var histories = new JpaRepositoryFactory(manager).getRepository(DocHistoryRepository.class);
            manager.getTransaction().begin();
            try {
                DocHistory pending = histories.findById(7L).orElseThrow();
                assertEquals(1, histories.updatePendingApprovalState(pending, "", 42));
                assertEquals(0, histories.updatePendingApprovalState(pending, "", 84));
                assertEquals(0, histories.deletePendingApproval(pending));
                manager.clear();
                DocHistory decided = histories.findById(7L).orElseThrow();
                assertEquals("", decided.getAwaitingApprove());
                assertEquals(42, decided.getDisapprovedBy());
            } finally {
                manager.getTransaction().rollback();
            }
        }
    }
}
