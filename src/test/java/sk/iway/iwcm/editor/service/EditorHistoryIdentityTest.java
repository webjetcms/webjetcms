package sk.iway.iwcm.editor.service;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.*;
import sk.iway.iwcm.doc.*;

/** Detached repository and mapping adapters; selection, mapper and permission decisions are real. */
class EditorHistoryIdentityTest extends EditorHistoryIdentityContract {
    private final Set<Integer> removed = new HashSet<>();
    @Override protected void openStore() {
        removed.clear();
        documents = mock(DocDetailsRepository.class);
        histories = mock(DocHistoryRepository.class);
        when(documents.findById(anyInt())).thenAnswer(call -> pageById(call.getArgument(0)));
        when(histories.findById(anyLong())).thenAnswer(call -> initialHistories().stream()
            .filter(row -> row.getId().equals(call.getArgument(0))).findFirst());
    }
    @Override protected void configureMappings(org.mockito.MockedStatic<MultigroupMappingDB> mappingCalls) {
        mappingCalls.when(() -> MultigroupMappingDB.getMasterDocId(anyInt())).thenAnswer(call -> masterId(call.getArgument(0)));
        mappingCalls.when(() -> MultigroupMappingDB.getSlaveMappings(anyInt())).thenAnswer(call -> slaves(call.getArgument(0)));
    }
    @Override protected void closeStore() { }
    @Override protected DocDetails pageById(int id) {
        return initialPages().stream().filter(row -> row.getDocId() == id && !removed.contains(id)).findFirst().orElse(null);
    }
    @Override protected void removePage(int id) { removed.add(id); }
    private int masterId(int id) {
        return initialMappings().stream().filter(row -> row.getDocId() == id).map(MultigroupMapping::getMasterId).findFirst().orElse(-1);
    }
    private List<MultigroupMapping> slaves(int id) {
        return initialMappings().stream().filter(row -> row.getMasterId() == id).toList();
    }
    @Override protected Map<String, String> snapshot() {
        Map<String, String> result = new LinkedHashMap<>();
        initialPages().stream().filter(row -> !removed.contains(row.getDocId())).forEach(row ->
            result.put("d"+row.getDocId(), row.getGroupId()+":"+row.getTitle()+":"+row.getData()+":"+row.getVirtualPath()));
        initialHistories().forEach(row -> result.put("h"+row.getId(), row.getDocId()+":"+row.getGroupId()+":"+row.getTitle()+":"+row.getData()));
        initialMappings().forEach(row -> result.put("m"+row.getDocId(), Integer.toString(row.getMasterId())));
        return result;
    }
}
