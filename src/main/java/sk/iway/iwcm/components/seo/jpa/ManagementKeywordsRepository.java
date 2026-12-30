package sk.iway.iwcm.components.seo.jpa;

import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import sk.iway.iwcm.system.datatable.spring.DomainIdRepository;

@Repository
public interface ManagementKeywordsRepository extends DomainIdRepository<ManagementKeywordsEntity, Long> {

    List<ManagementKeywordsEntity> findAllByDomainIdAndDocIdOrderByIdAsc(int domainId, int docId);

    List<ManagementKeywordsEntity> findAllByDocId(int docId);

    @Query("select k from ManagementKeywordsEntity k where k.docId is not null and (lower(k.domain) = lower(?1) or lower(k.domain) = lower(?2))")
    List<ManagementKeywordsEntity> findAssignmentsForRename(String oldDomain, String newDomain);

    @Query("select distinct k.docId from ManagementKeywordsEntity k where k.domainId = ?1 and k.docId is not null")
    List<Integer> assignedPages(int domainId);

    @Query("select distinct k.author from ManagementKeywordsEntity k where k.domainId = ?1 and k.author is not null")
    List<Integer> getDistinctUserIds(int domainId);

    @Query("select distinct k.domain from ManagementKeywordsEntity k where k.domainId = ?1 and k.domain like ?2")
    List<String> getDistinctDomainsLike(int domainId, String param);

    @Query("select k.searchBot from ManagementKeywordsEntity k where k.domainId = ?1 and k.searchBot like ?2 group by k.searchBot order by count(k.searchBot) desc")
    List<String> getMostUsedBotsLike(int domainId, String param);
}
