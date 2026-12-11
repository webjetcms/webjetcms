package sk.iway.iwcm.components.ai.skills;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;

import sk.iway.iwcm.system.datatable.spring.DomainIdRepository;

public interface AiSkillRepository extends DomainIdRepository<AiSkillEntity, Long> {

    /** Returns the case-insensitive identity without changing the stored or displayed name. */
    static String nameKey(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    /** Deduplicates references before their domain-scoped repository lookup. */
    static Set<String> nameKeys(Collection<String> names) {
        return names.stream().map(AiSkillRepository::nameKey).collect(Collectors.toSet());
    }

    /** Excludes ambiguous database rows instead of assigning an arbitrary skill's instructions or tools. */
    static Set<String> unambiguousNameKeys(Collection<String> names) {
        return names.stream().collect(Collectors.groupingBy(AiSkillRepository::nameKey, Collectors.counting()))
                .entrySet().stream().filter(entry -> entry.getValue() == 1L)
                .map(Map.Entry::getKey).collect(Collectors.toSet());
    }

    record SkillPreview(String name, String description) {
        public SkillPreview {
            if (description == null) description = "";
        }
    }

    @Query("select new sk.iway.iwcm.components.ai.skills.AiSkillRepository$SkillPreview(s.name, s.description) " +
            "from AiSkillEntity s where s.domainId = ?1 order by s.name")
    List<SkillPreview> findPreviews(int domainId);

    /** Finds catalog identities independently of the database's default case sensitivity. */
    @Query("select s from AiSkillEntity s where s.domainId = ?1 and lower(s.name) = lower(?2) order by s.id")
    List<AiSkillEntity> findCatalogMatches(int domainId, String name, Pageable pageable);

    /** Checks linked names using lowercase keys without loading the instruction bodies. */
    @Query("select s.name from AiSkillEntity s where s.domainId = ?1 and lower(s.name) in ?2")
    List<String> findLinkedNamesIgnoreCase(int domainId, Collection<String> lowercaseNames);

    /** Loads linked skills using lowercase keys; callers must reject ambiguous identities. */
    @Query("select s from AiSkillEntity s where s.domainId = ?1 and lower(s.name) in ?2 order by s.name")
    List<AiSkillEntity> findByDomainIdAndNameInIgnoreCase(int domainId, Collection<String> lowercaseNames);

    boolean existsByDomainIdAndNameIgnoreCaseAndIdNot(int domainId, String name, long excludedId);
}
