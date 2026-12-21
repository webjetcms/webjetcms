package sk.iway.iwcm.editor.service;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.*;
import java.util.regex.Pattern;

import org.mockito.MockedConstruction;

import sk.iway.iwcm.database.SimpleQuery;
import sk.iway.iwcm.doc.*;
import sk.iway.iwcm.editor.rest.*;

/** Detached repository and SQL adapters; recover, approval and folder permission decisions are real. */
class RecoverTargetTest extends RecoverTargetContract {
    private final Map<Integer, DocDetails> pageStore = new LinkedHashMap<>();
    private final Map<Long, DocHistory> historyStore = new LinkedHashMap<>();
    private final Map<Integer, GroupDetails> groupStore = new LinkedHashMap<>();
    private final Map<Long, GroupSchedulerDto> scheduleStore = new LinkedHashMap<>();
    private MockedConstruction<SimpleQuery> queries;

    @Override protected void openStore() {
        pageStore.clear(); historyStore.clear(); groupStore.clear(); scheduleStore.clear();
        initialPages().forEach(row -> pageStore.put(row.getDocId(), row));
        initialHistories().forEach(row -> historyStore.put(row.getId(), row));
        initialGroups().forEach(row -> groupStore.put(row.getGroupId(), row));
        initialSchedules().forEach(row -> scheduleStore.put(row.getId(), row));
        documents = mock(DocDetailsRepository.class);
        histories = mock(DocHistoryRepository.class);
        schedules = mock(GroupSchedulerDtoRepository.class);
        when(documents.findById(anyLong())).thenAnswer(call -> Optional.ofNullable(pageById(call.<Long>getArgument(0).intValue())));
        when(documents.save(any())).thenAnswer(call -> {
            DocDetails row = call.getArgument(0); pageStore.put(row.getDocId(), copy(row)); return row;
        });
        when(histories.findMaxHistoryId(anyInt(), anyBoolean())).thenAnswer(call -> historyRows().stream()
            .filter(row -> row.getDocId() == call.<Integer>getArgument(0) && row.getActual() == call.<Boolean>getArgument(1))
            .map(DocHistory::getHistoryId).max(Integer::compareTo));
        when(histories.findMaxHistoryId(anyInt())).thenAnswer(call -> historyRows().stream()
            .filter(row -> row.getDocId() == call.<Integer>getArgument(0)).map(DocHistory::getHistoryId).max(Integer::compareTo).orElse(null));
        when(histories.findById(anyLong())).thenAnswer(call -> historyRows().stream()
            .filter(row -> row.getId().equals(call.getArgument(0))).findFirst());
        when(histories.findByDocIdInActual(any())).thenAnswer(call -> historyRows().stream()
            .filter(row -> call.<List<Integer>>getArgument(0).contains(row.getDocId()) && row.getActual()).toList());
        when(histories.findTopByDocIdOrderBySaveDateDesc(anyInt())).thenAnswer(call -> historyRows().stream()
            .filter(row -> row.getDocId() == call.<Integer>getArgument(0)).max(Comparator.comparing(DocHistory::getSaveDate)));
        when(schedules.findFirstByGroupIdAndWhenToPublishNullOrderBySaveDateDesc(anyLong())).thenAnswer(call -> schedulerRows().stream()
            .filter(row -> row.getGroupId().longValue() == call.<Long>getArgument(0) && row.getWhenToPublish() == null)
            .max(Comparator.comparing(GroupSchedulerDto::getSaveDate)).orElse(null));
        queries = mockConstruction(SimpleQuery.class, withSettings().defaultAnswer(call -> {
            String name = call.getMethod().getName();
            if (!List.of("execute", "executeWithUpdateCount", "forListInteger").contains(name)) return RETURNS_DEFAULTS.answer(call);
            String statement = call.getArgument(0); sql.add(statement);
            if (name.equals("forListInteger")) return List.of(301,302,303);
            if (statement.startsWith("UPDATE groups SET parent_group_id=")) {
                Object[] args = (Object[]) call.getRawArguments()[1];
                GroupDetails group = groupStore.get((Integer) args[1]);
                if (group == null) return 0;
                group.setParentGroupId((Integer) args[0]);
                return 1;
            } else if (statement.startsWith("UPDATE documents SET available=")) {
                var ids = Pattern.compile("\\d+").matcher(statement.substring(statement.indexOf("WHERE")));
                while (ids.find()) {
                    DocDetails row = pageStore.get(Integer.parseInt(ids.group()));
                    row.setAvailable(statement.contains("available=" + sk.iway.iwcm.DB.getBooleanSql(true)));
                    row.setSyncStatus(1);
                }
            } else throw new AssertionError("Unexpected SQL: " + statement);
            return null;
        }));
    }

    @Override protected void closeStore() { if (queries != null) queries.close(); }
    @Override protected List<DocDetails> pages() { return pageStore.values().stream().map(RecoverTargetTest::copy).toList(); }
    @Override protected List<DocHistory> historyRows() { return new ArrayList<>(historyStore.values()); }
    @Override protected List<GroupSchedulerDto> schedulerRows() { return new ArrayList<>(scheduleStore.values()); }
    @Override protected List<GroupDetails> groupRows() { return groupStore.values().stream()
        .map(row -> folder(row.getGroupId(), row.getParentGroupId(), row.getFullPath())).toList(); }

    @Override protected void fixture(String change) {
        switch (change) {
            case "missing-page" -> pageStore.remove(101);
            case "missing-folder" -> groupStore.remove(44);
            case "no-history" -> historyStore.values().removeIf(row -> row.getDocId() == 101);
            case "missing-target" -> groupStore.remove(22);
            case "own-latest" -> historyStore.remove(7L);
            case "non-trash" -> pageStore.get(101).setGroupId(66);
            case "no-folder-history" -> scheduleStore.values().removeIf(row -> row.getGroupId() == 44);
            case "missing-parent" -> scheduleStore.get(7L).setParentGroupId(999);
            case "trash-parent" -> scheduleStore.get(7L).setParentGroupId(11);
            case "root-parent" -> scheduleStore.get(7L).setParentGroupId(0);
            default -> throw new AssertionError(change);
        }
    }

    @Override protected Map<String, String> snapshot() {
        Map<String, String> result = new LinkedHashMap<>();
        pages().forEach(row -> result.put("d"+row.getDocId(), row.getGroupId()+":"+row.getTitle()+":"+row.getData()+":"+row.isAvailable()+":"+row.getSyncStatus()));
        historyRows().forEach(row -> result.put("h"+row.getId(), row.getDocId()+":"+row.getGroupId()+":"+row.getData()+":"+row.getActual()+":"+row.isAvailable()));
        groupRows().forEach(row -> result.put("g"+row.getGroupId(), row.getParentGroupId()+":"+row.getFullPath()));
        schedulerRows().forEach(row -> result.put("s"+row.getId(), row.getGroupId()+":"+row.getParentGroupId()+":"+row.getSaveDate()+":"+row.getWhenToPublish()));
        return result;
    }

    private static DocDetails copy(DocDetails source) {
        DocDetails row = page(source.getDocId(), source.getGroupId());
        row.setTitle(source.getTitle()); row.setData(source.getData()); row.setAvailable(source.isAvailable());
        row.setVirtualPath(source.getVirtualPath()); row.setSyncStatus(source.getSyncStatus()); return row;
    }
}
