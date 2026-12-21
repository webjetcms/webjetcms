package sk.iway.iwcm.editor.service;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import sk.iway.iwcm.doc.*;

/** Detached repository doubles; the same editor decision contract also runs against EclipseLink. */
class EditorImmediateApprovalTest extends EditorImmediateApprovalContract {
    private final Map<Integer, DocDetails> pageRows = new LinkedHashMap<>();
    private final Map<Long, DocHistory> historiesById = new LinkedHashMap<>();

    @Override protected void openStore() {
        pageRows.clear(); historiesById.clear();
        pageRows.put(101, page(101, 22)); pageRows.put(202, page(202, 33));
        historiesById.put(7L, history(7, 101)); historiesById.put(8L, history(8, 202));
        documents = mock(DocDetailsRepository.class);
        histories = mock(DocHistoryRepository.class);
        when(documents.getGroupId(anyInt())).thenAnswer(call -> {
            DocDetails page = pageRows.get(call.getArgument(0));
            return page == null ? null : Long.valueOf(page.getGroupId());
        });
        when(documents.save(any())).thenAnswer(call -> {
            DocDetails page = call.getArgument(0); pageRows.put(page.getDocId(), copy(page)); return page;
        });
        when(documents.saveAndFlush(any())).thenAnswer(call -> documents.save(call.getArgument(0)));
        when(histories.save(any())).thenAnswer(call -> {
            DocHistory history = call.getArgument(0); historiesById.put(history.getId(), copy(history)); return history;
        });
        when(histories.saveAndFlush(any())).thenAnswer(call -> histories.save(call.getArgument(0)));
        when(histories.findById(anyLong())).thenAnswer(call -> Optional.ofNullable(historiesById.get(call.getArgument(0))).map(EditorImmediateApprovalTest::copy));
    }

    @Override protected void closeStore() { }
    @Override protected void removePage(int id) { pageRows.remove(id); }
    @Override protected List<DocDetails> pages() { return pageRows.values().stream().map(EditorImmediateApprovalTest::copy).toList(); }
    @Override protected List<DocHistory> historyRows() { return historiesById.values().stream().map(EditorImmediateApprovalTest::copy).toList(); }

    private static DocDetails copy(DocDetails source) {
        DocDetails result = page(source.getDocId(), source.getGroupId());
        result.setTitle(source.getTitle()); result.setData(source.getData()); result.setAvailable(source.isAvailable());
        result.setPasswordProtected(source.getPasswordProtected()); result.setSortPriority(source.getSortPriority());
        return result;
    }

    private static DocHistory copy(DocHistory source) {
        DocHistory result = history(source.getHistoryId(), source.getDocId());
        result.setGroupId(source.getGroupId()); result.setAwaitingApprove(source.getAwaitingApprove());
        result.setApprovedBy(source.getApprovedBy()); result.setDisapprovedBy(source.getDisapprovedBy());
        result.setActual(source.getActual()); result.setAvailable(source.isAvailable()); result.setApproveDate(source.getApproveDate());
        result.setPublicable(source.getPublicable());
        return result;
    }
}
