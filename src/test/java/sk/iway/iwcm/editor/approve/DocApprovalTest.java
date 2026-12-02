package sk.iway.iwcm.editor.approve;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import sk.iway.iwcm.doc.*;

/** Decision regressions with detached repository doubles; SQL is tested in the integration variant. */
class DocApprovalTest extends DocApprovalContract {
    private final Map<Long, DocHistory> rows = new LinkedHashMap<>();
    private final Map<Integer, DocDetails> pages = new LinkedHashMap<>();

    @Override protected void openStore() {
        rows.clear();
        pages.clear();
        fixtures().forEach(row -> rows.put(row.getId(), copy(row)));
        pageFixtures().forEach(page -> pages.put(page.getDocId(), copy(page)));
        histories = mock(DocHistoryRepository.class);
        documents = mock(DocDetailsRepository.class);
        when(histories.findById(anyLong())).thenAnswer(call -> Optional.ofNullable(rows.get(call.getArgument(0))).map(DocApprovalTest::copy));
        when(histories.saveAndFlush(any())).thenAnswer(call -> {
            DocHistory row = call.getArgument(0);
            rows.put(row.getId(), copy(row));
            return row;
        });
        when(histories.updatePendingApprovalState(any(DocHistory.class), anyString(), nullable(Integer.class)))
            .thenAnswer(call -> {
                DocHistory snapshot = call.getArgument(0);
                DocHistory row = rows.get(snapshot.getId());
                if (!pending(row, snapshot, snapshot.getAwaitingApprove())) return 0;
                row.setAwaitingApprove(call.getArgument(1));
                row.setDisapprovedBy(call.getArgument(2));
                row.setSyncStatus(1);
                return 1;
            });
        when(histories.deletePendingApproval(any(DocHistory.class))).thenAnswer(call -> {
            DocHistory snapshot = call.getArgument(0);
            DocHistory row = rows.get(snapshot.getId());
            if (!pending(row, snapshot, snapshot.getAwaitingApprove()) || !Boolean.TRUE.equals(row.getIsDelete())) return 0;
            rows.remove(row.getId());
            return 1;
        });
        doAnswer(call -> {
            rows.values().stream().filter(row -> row.getDocId() == call.<Integer>getArgument(1)).forEach(row -> row.setAwaitingApprove(call.getArgument(0)));
            return null;
        }).when(histories).updateAwaitingApprove(anyString(), anyInt());
        when(documents.findById(anyInt())).thenAnswer(call -> copy(pages.get(call.getArgument(0))));
        when(documents.saveAndFlush(any())).thenAnswer(call -> {
            DocDetails page = call.getArgument(0);
            pages.put(page.getDocId(), copy(page));
            return page;
        });
        doAnswer(call -> {
            pages.get(call.getArgument(1)).setAvailable(call.getArgument(0));
            return null;
        }).when(documents).updateAvailableStatus(anyBoolean(), anyInt());
    }

    @Override protected void closeStore() { }
    @Override protected List<DocHistory> historyRows() { return rows.values().stream().map(DocApprovalTest::copy).toList(); }
    @Override protected List<DocDetails> documentRows() { return pages.values().stream().map(DocApprovalTest::copy).toList(); }
    @Override protected void replace(DocHistory history) { rows.put(history.getId(), copy(history)); }

    private static boolean pending(DocHistory row, DocHistory snapshot, String awaiting) {
        return row != null && row.getDocId() == snapshot.getDocId() && row.getGroupId() == snapshot.getGroupId()
            && !Boolean.TRUE.equals(row.getActual()) && Integer.valueOf(-1).equals(row.getApprovedBy())
            && (row.getDisapprovedBy() == null || row.getDisapprovedBy() <= 0)
            && java.util.Objects.equals(row.getIsDelete(), snapshot.getIsDelete()) && awaiting.equals(row.getAwaitingApprove()) && !awaiting.isEmpty();
    }

    private static DocHistory copy(DocHistory row) {
        DocHistory result = new DocHistory();
        result.setId(row.getId());
        result.setDocId(row.getDocId());
        result.setGroupId(row.getGroupId());
        result.setAuthorId(row.getAuthorId());
        result.setUserDetails(row.getUserDetails());
        result.setTitle(row.getTitle());
        result.setData(row.getData());
        result.setAwaitingApprove(row.getAwaitingApprove());
        result.setApprovedBy(row.getApprovedBy());
        result.setDisapprovedBy(row.getDisapprovedBy());
        result.setActual(row.getActual());
        result.setIsDelete(row.getIsDelete());
        result.setPublicable(row.getPublicable());
        result.setSyncStatus(row.getSyncStatus());
        return result;
    }

    private static DocDetails copy(DocDetails page) {
        DocDetails result = new DocDetails();
        result.setDocId(page.getDocId());
        result.setGroupId(page.getGroupId());
        result.setTitle(page.getTitle());
        result.setData(page.getData());
        result.setAvailable(page.isAvailable());
        result.setSyncStatus(page.getSyncStatus());
        return result;
    }
}
