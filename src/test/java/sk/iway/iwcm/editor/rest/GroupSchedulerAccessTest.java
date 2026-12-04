package sk.iway.iwcm.editor.rest;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

/** Mock persistence and Criteria composition; the same cases also run against real EclipseLink. */
class GroupSchedulerAccessTest extends GroupSchedulerAccessContract {
    private Map<Long, GroupSchedulerDto> rows;

    @Override
    @SuppressWarnings("unchecked")
    protected void openRepository() {
        rows = new LinkedHashMap<>();
        fixtures().forEach(row -> rows.put(row.getId(), row));
        repository = mock(GroupSchedulerDtoRepository.class);
        when(repository.findById(anyLong())).thenAnswer(call -> Optional.ofNullable(rows.get(call.getArgument(0))));
        when(repository.existsById(anyLong())).thenAnswer(call -> rows.containsKey(call.getArgument(0)));
        when(repository.getReferenceById(anyLong())).thenAnswer(call -> rows.get(call.getArgument(0)));
        doAnswer(call -> rows.remove(call.<GroupSchedulerDto>getArgument(0).getId())).when(repository).delete(any(GroupSchedulerDto.class));
        when(repository.findAll(any(Specification.class), any(Pageable.class))).thenAnswer(call -> {
            Specification<GroupSchedulerDto> spec = call.getArgument(0);
            return new PageImpl<>(select(spec), call.getArgument(1), select(spec).size());
        });
    }

    @Override protected List<GroupSchedulerDto> committedRows() { return List.copyOf(rows.values()); }
    @Override protected void closeRepository() { }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private List<GroupSchedulerDto> select(Specification<GroupSchedulerDto> spec) {
        Map<Object, Function<GroupSchedulerDto, Object>> paths = new LinkedHashMap<>();
        Map<Predicate, java.util.function.Predicate<GroupSchedulerDto>> conditions = new LinkedHashMap<>();
        Root<GroupSchedulerDto> root = mock(Root.class);
        when(root.get(anyString())).thenAnswer(call -> {
            String field = call.getArgument(0);
            Path path = mock(Path.class);
            Function<GroupSchedulerDto, Object> value = row -> switch (field) {
                case "groupId" -> row.getGroupId();
                case "whenToPublish" -> row.getWhenToPublish();
                default -> throw new AssertionError("Unexpected test field: " + field);
            };
            paths.put(path, value);
            when(path.getJavaType()).thenReturn(field.equals("groupId") ? Integer.class : java.util.Date.class);
            when(path.in(anyCollection())).thenThrow(new AssertionError("Scheduler folder scope must use equality, not an IN list"));
            return path;
        });
        CriteriaBuilder builder = mock(CriteriaBuilder.class);
        when(builder.equal(any(), any(Object.class))).thenAnswer(call -> condition(conditions,
            row -> Objects.equals(paths.get(call.getArgument(0)).apply(row), call.getArgument(1))));
        when(builder.isNull(any())).thenAnswer(call -> condition(conditions, row -> paths.get(call.getArgument(0)).apply(row) == null));
        when(builder.isNotNull(any())).thenAnswer(call -> condition(conditions, row -> paths.get(call.getArgument(0)).apply(row) != null));
        when(builder.disjunction()).thenAnswer(call -> condition(conditions, row -> false));
        when(builder.and(any(Predicate[].class))).thenAnswer(call -> {
            Predicate[] predicates = (Predicate[]) call.getRawArguments()[0];
            return condition(conditions, row -> java.util.Arrays.stream(predicates).allMatch(p -> conditions.get(p).test(row)));
        });
        Predicate predicate = spec.toPredicate(root, null, builder);
        return rows.values().stream().filter(conditions.get(predicate)).toList();
    }

    private Predicate condition(Map<Predicate, java.util.function.Predicate<GroupSchedulerDto>> conditions,
            java.util.function.Predicate<GroupSchedulerDto> condition) {
        Predicate predicate = mock(Predicate.class);
        conditions.put(predicate, condition);
        return predicate;
    }
}
