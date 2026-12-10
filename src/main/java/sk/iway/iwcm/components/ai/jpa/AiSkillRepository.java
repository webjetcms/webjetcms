package sk.iway.iwcm.components.ai.jpa;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;

import sk.iway.iwcm.system.datatable.spring.DomainIdRepository;

public interface AiSkillRepository extends DomainIdRepository<AiSkillEntity, Long> {

    record SkillPreview(String name, String description) {
        public SkillPreview {
            if (description == null) description = "";
        }
    }

    @Query("select new sk.iway.iwcm.components.ai.jpa.AiSkillRepository$SkillPreview(s.name, s.description) " +
            "from AiSkillEntity s where s.domainId = ?1 order by s.name")
    List<SkillPreview> findPreviews(int domainId);

    @Query("select s.name from AiSkillEntity s where s.domainId = ?1 and s.name in ?2")
    List<String> findLinkedNames(int domainId, Collection<String> names);

    List<AiSkillEntity> findByDomainIdAndNameInOrderByNameAsc(int domainId, Collection<String> names);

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
