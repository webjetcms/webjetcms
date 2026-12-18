package sk.iway.iwcm.editor.approve;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.sql.*;
import java.util.*;
import java.util.function.Function;
import jakarta.persistence.criteria.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import sk.iway.iwcm.doc.*;

/** Detached Criteria/JDBC fixture adapters; the controller, specification and legacy mapper are real. */
class WebApproveAssignmentTest extends WebApproveAssignmentContract {
    @Override @SuppressWarnings("unchecked") protected void openStore() {
        histories = mock(DocHistoryRepository.class);
        when(histories.existsById(anyLong())).thenAnswer(call -> fixtures().stream().anyMatch(row -> row.getId().equals(call.getArgument(0))));
        when(histories.findById(anyLong())).thenAnswer(call -> fixtures().stream().filter(row -> row.getId().equals(call.getArgument(0))).findFirst());
        when(histories.findOne(any(Specification.class))).thenAnswer(call -> select(call.getArgument(0)).stream().findFirst());
        when(histories.findAll(any(Specification.class), any(Pageable.class))).thenAnswer(call -> {
            List<DocHistory> rows = select(call.getArgument(0));
            return new PageImpl<>(rows, call.getArgument(1), rows.size());
        });
        sqlConnection = this::connection;
    }
    @Override protected void closeStore() { }
    @Override protected Map<String, String> snapshot() {
        Map<String, String> state = new LinkedHashMap<>();
        fixtures().forEach(row -> state.put("h"+row.getId(), row.getDocId()+":"+row.getGroupId()+":"+row.getAwaitingApprove()+":"+row.getTitle()+":"+row.getData()));
        return state;
    }

    private Connection connection() throws SQLException {
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        when(connection.prepareStatement("SELECT group_id, doc_id, history_id FROM documents_history WHERE awaiting_approve LIKE ?")).thenReturn(statement);
        String[] pattern = {null};
        doAnswer(call -> { pattern[0] = call.getArgument(1); return null; }).when(statement).setObject(eq(1), anyString());
        when(statement.executeQuery()).thenAnswer(call -> {
            if (pattern[0] == null) throw new AssertionError("Expected the production assignment parameter binding");
            String token = pattern[0].replace("%", "");
            List<DocHistory> rows = fixtures().stream().filter(row -> row.getAwaitingApprove() != null && row.getAwaitingApprove().contains(token)).toList();
            ResultSet rs = mock(ResultSet.class); int[] index = {-1};
            when(rs.next()).thenAnswer(next -> ++index[0] < rows.size());
            when(rs.getInt(anyString())).thenAnswer(value -> {
                DocHistory row = rows.get(index[0]);
                return switch (value.<String>getArgument(0)) {
                    case "group_id" -> row.getGroupId(); case "doc_id" -> row.getDocId(); case "history_id" -> row.getHistoryId();
                    default -> throw new AssertionError("Unexpected column");
                };
            });
            return rs;
        });
        return connection;
    }

    @SuppressWarnings({"unchecked", "rawtypes"}) private List<DocHistory> select(Specification<DocHistory> spec) {
        Map<Object, Function<DocHistory, Object>> paths = new IdentityHashMap<>();
        Map<Predicate, java.util.function.Predicate<DocHistory>> conditions = new IdentityHashMap<>();
        Root<DocHistory> root = mock(Root.class);
        when(root.get(anyString())).thenAnswer(call -> {
            String field = call.getArgument(0); Path path = mock(Path.class);
            Function<DocHistory, Object> value = row -> switch (field) {
                case "id" -> row.getId(); case "docId" -> row.getDocId();
                case "groupId" -> row.getGroupId(); case "awaitingApprove" -> row.getAwaitingApprove();
                default -> throw new AssertionError("Unexpected field: "+field);
            };
            paths.put(path, value);
            when(path.getJavaType()).thenReturn(field.equals("id") ? Long.class : field.equals("awaitingApprove") ? String.class : Integer.class);
            when(path.in(anyCollection())).thenAnswer(in -> {
                Collection<?> values = new ArrayList<>(in.<Collection<?>>getArgument(0));
                return condition(conditions, row -> values.stream().anyMatch(item -> equal(value.apply(row), item)));
            });
            return path;
        });
        CriteriaBuilder builder = mock(CriteriaBuilder.class);
        when(builder.equal(any(Expression.class), any(Object.class))).thenAnswer(call -> condition(conditions,
            row -> equal(paths.get(call.getArgument(0)).apply(row), call.getArgument(1))));
        when(builder.isNotNull(any())).thenAnswer(call -> condition(conditions, row -> paths.get(call.getArgument(0)).apply(row) != null));
        when(builder.like(any(Expression.class), anyString())).thenAnswer(call -> condition(conditions, row -> {
            Object value = paths.get(call.getArgument(0)).apply(row);
            return value != null && value.toString().contains(call.<String>getArgument(1).replace("%", ""));
        }));
        when(builder.not(any(Expression.class))).thenAnswer(call -> condition(conditions, row -> !conditions.get(call.getArgument(0)).test(row)));
        when(builder.and(any(Predicate[].class))).thenAnswer(call -> {
            Predicate[] items = (Predicate[]) call.getRawArguments()[0];
            return condition(conditions, row -> Arrays.stream(items).allMatch(item -> conditions.get(item).test(row)));
        });
        when(builder.and(any(Expression.class), any(Expression.class))).thenAnswer(call -> condition(conditions,
            row -> conditions.get(call.getArgument(0)).test(row) && conditions.get(call.getArgument(1)).test(row)));
        Predicate predicate = spec.toPredicate(root, null, builder);
        return fixtures().stream().filter(conditions.get(predicate)).toList();
    }
    private static boolean equal(Object first, Object second) {
        return first instanceof Number a && second instanceof Number b ? a.longValue() == b.longValue() : Objects.equals(first, second);
    }
    private static Predicate condition(Map<Predicate, java.util.function.Predicate<DocHistory>> conditions,
            java.util.function.Predicate<DocHistory> test) {
        Predicate predicate = mock(Predicate.class); conditions.put(predicate, test); return predicate;
    }
}
