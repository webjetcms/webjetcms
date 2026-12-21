package sk.iway.iwcm.doc;

import java.util.Date;
import java.util.List;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.util.Optional;

/** Stores page revisions and resolves their approval, publication and recovery state. */
@Repository
public interface DocHistoryRepository extends JpaRepository<DocHistory, Long>, JpaSpecificationExecutor<DocHistory> {

    boolean existsByIdAndDocId(Long id, int docId);

    List<DocHistory> findByDocIdAndPublicableTrueOrderByIdDesc(Integer docId);

    List<DocHistory> findByPublicableTrue();

    List<DocHistory> findByDocIdAndPublishStartDateBetween(Integer docId, Date publishStartDateFrom, Date publishStartDateTo);

    //
    @Query(value = "SELECT history_id FROM documents_history WHERE doc_id = ?1 AND history_id < ?2 AND publicable = ?3 AND author_id = ?4", nativeQuery=true)
    public List<Integer> findOldHistoryIds(int docId, Long historyId, boolean publicable, int authorId);

    //
    @Transactional
    @Modifying
    @Query(value = "DELETE FROM DocHistory WHERE id IN :historyIds AND approvedBy = -1 AND authorId = :authorId")
    public void deleteHistoryOnPublish(@Param("historyIds")List<Integer> historyIds, @Param("authorId")int authorId);

    @Transactional
    @Modifying
    @Query(value = "DELETE FROM DocHistory WHERE id = :historyIds AND publicable = :publicable")
    public void deleteByIdPublicable(@Param("historyIds")Long historyId, @Param("publicable")boolean publicable);

    /** Rechecks publication and approval state when deleting a version of the authorized page. */
    @Transactional
    @Modifying
    @Query("DELETE FROM DocHistory dh WHERE dh.id = :historyId AND dh.docId = :docId "
        + "AND (dh.actual IS NULL OR dh.actual = false) AND (dh.awaitingApprove IS NULL OR dh.awaitingApprove = '') "
        + "AND (:cleanup = true OR (dh.publicable = true AND dh.publishStartDate > :now))")
    int deleteDeletableById(@Param("historyId") Long historyId, @Param("docId") int docId,
        @Param("cleanup") boolean cleanup, @Param("now") Date now);

    //
    @Query(value = "SELECT history_id FROM documents_history WHERE doc_id = ?1 AND history_id < ?2", nativeQuery=true)
    public List<Integer> findOldHistoryIds(int docId, int historyId);

    //
    @Transactional
    @Modifying
    @Query(value = "UPDATE DocHistory SET actual = :actual, awaitingApprove = :awaitingApprove WHERE id IN :historyIds")
    public void updateActualHistory(@Param("actual")boolean actual, @Param("awaitingApprove")String awaitingApprove, @Param("historyIds")List<Integer> historyIds);

    @Transactional
    @Modifying
    @Query(value = "UPDATE DocHistory SET actual = :actual WHERE id IN :historyIds")
    public void updateActual(@Param("actual")boolean actual, @Param("historyIds")List<Integer> historyIds);

    /** Updates only the pending state of the history snapshot authorized by the service. */
    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE DocHistory dh SET dh.awaitingApprove = :next, dh.disapprovedBy = :disapprovedBy, dh.syncStatus = 1 "
        + "WHERE dh.id = :#{#history.id} AND dh.docId = :#{#history.docId} AND dh.groupId = :#{#history.groupId} "
        + "AND dh.awaitingApprove = :#{#history.awaitingApprove} AND dh.approvedBy = -1 "
        + "AND (dh.actual IS NULL OR dh.actual = false) AND (dh.disapprovedBy IS NULL OR dh.disapprovedBy <= 0) "
        + "AND (dh.isDelete = :#{#history.isDelete} OR (dh.isDelete IS NULL AND :#{#history.isDelete} IS NULL))")
    int updatePendingApprovalState(@Param("history") DocHistory history, @Param("next") String next,
        @Param("disapprovedBy") Integer disapprovedBy);

    /** Removes the authorized pending delete request before page changes or notifications. */
    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM DocHistory dh WHERE dh.id = :#{#history.id} "
        + "AND dh.docId = :#{#history.docId} AND dh.groupId = :#{#history.groupId} "
        + "AND dh.awaitingApprove = :#{#history.awaitingApprove} AND dh.approvedBy = -1 "
        + "AND (dh.actual IS NULL OR dh.actual = false) AND (dh.disapprovedBy IS NULL OR dh.disapprovedBy <= 0) AND dh.isDelete = true")
    int deletePendingApproval(@Param("history") DocHistory history);

    //
    @Transactional
    @Modifying
    @Query(value = "UPDATE DocHistory SET awaitingApprove = :awaitingApprove, disapprovedBy = :disapprovedBy, syncStatus = 1 WHERE id = :historyId")
    public void rejectDocHistory(@Param("awaitingApprove")String awaitingApprove, @Param("disapprovedBy")Integer disapprovedBy, @Param("historyId")Integer historyId);

    //
    @Transactional
    @Modifying
    @Query(value = "UPDATE DocHistory SET awaitingApprove = :awaitingApprove, syncStatus = 1 WHERE docId = :docId")
    public void updateAwaitingApprove(@Param("awaitingApprove")String awaitingApprove, @Param("docId")Integer docId);

    @Query(value = "SELECT max(history_id) AS max FROM documents_history WHERE doc_id=? AND actual=?", nativeQuery=true)
    public Optional<Integer> findMaxHistoryId(int docId, boolean actual);

    @Query(value = "SELECT max(history_id) AS max FROM documents_history WHERE doc_id=?", nativeQuery=true)
    public Integer findMaxHistoryId(int docId);

    @Query(value = "SELECT group_id FROM documents_history WHERE history_id=?", nativeQuery=true)
    public Optional<Integer> findGroupIdById(Long id);

    /** A historical page location for resolving upload folders without loading revision content. */
    interface PageGroup {
        Integer getDocId();
        Integer getGroupId();
    }

    /**
     * Finds the folders used before pages moved to Trash, excluding deletion requests and rejected revisions.
     * Media cleanup keeps the last row per page, so the published location takes precedence over a newer draft.
     *
     * @param trashIds Trash root IDs across domains
     * @return locations in ascending history ID order within each priority, with published locations last
     */
    @Query("SELECT h.docId AS docId, h.groupId AS groupId FROM DocHistory h WHERE h.id IN "
        + "(SELECT MAX(v.id) FROM DocHistory v WHERE v.docId IN (SELECT d.id FROM DocDetails d WHERE d.groupId IN :trashIds) "
        + "AND v.groupId NOT IN :trashIds AND (v.isDelete IS NULL OR v.isDelete = false) "
        + "AND (v.disapprovedBy IS NULL OR v.disapprovedBy <= 0) GROUP BY v.docId, v.actual) "
        + "ORDER BY CASE WHEN h.actual = true THEN 1 ELSE 0 END, h.id")
    List<PageGroup> findGroupsBeforeTrash(@Param("trashIds") Set<Integer> trashIds);

    @Query(value = "SELECT dh FROM DocHistory dh WHERE dh.docId IN :docIds AND dh.actual = 1")
    public List<DocHistory> findByDocIdInActual(@Param("docIds")List<Integer> docIds);

    public Optional<DocHistory> findTopByDocIdOrderBySaveDateDesc(Integer docId);

    @Transactional
    @Modifying
    @Query(value = "UPDATE DocHistory dh SET dh.actual = :actual WHERE dh.id IN :historyIds")
    public void updateActual(@Param("actual")boolean actual, @Param("historyIds")int[] historyIds);

    @Transactional
    @Modifying
    @Query(value = "UPDATE DocHistory dh SET dh.publicable = :publicable, dh.actual = :actual, dh.approvedBy = :approvedBy, dh.syncStatus = 1, dh.available = :available WHERE dh.id = :historyId")
    public void updatePublicableAndActual(@Param("publicable")boolean publicable, @Param("actual")boolean actual, @Param("approvedBy")int approvedBy, @Param("available")boolean available, @Param("historyId")int historyId);

    @Query(value = "SELECT dh.publicable FROM DocHistory dh WHERE dh.docId = :docIds")
    public List<Boolean> getPublicableByDocIdIn(@Param("docIds")Integer docIds);

    @Query(value = "SELECT dh.id FROM DocHistory dh WHERE dh.docId = :docIds")
    public Optional<List<Integer>> getHisotryIdsByDocIdIn(@Param("docIds") Integer docIds);

    @Query(value = "SELECT dh FROM DocHistory dh WHERE dh.publicable = true AND ( dh.awaitingApprove IS NULL OR dh.awaitingApprove = '' ) AND dh.publishStartDate IS NOT NULL")
    public Optional<List<DocHistory>> getPublicableThatAreNotAwaitingToApprove();

    /** Returns scheduled versions, approval requests and the latest unapproved draft, excluding deleted versions. */
    @Query("SELECT dh FROM DocHistory dh WHERE dh.groupId = :groupId AND (dh.isDelete IS NULL OR dh.isDelete = false) "
        + "AND (dh.publicable = true OR (dh.awaitingApprove IS NOT NULL AND dh.awaitingApprove <> '') "
        + "OR (dh.actual = false AND dh.approvedBy = -1 AND (dh.disapprovedBy IS NULL OR dh.disapprovedBy <= 0) "
        + "AND dh.id = (SELECT MAX(latest.id) FROM DocHistory latest WHERE latest.docId = dh.docId)))")
    List<DocHistory> findPendingByGroupId(@Param("groupId") int groupId);

    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE DocHistory SET virtualPath = :virtualPath, syncStatus = 1 WHERE id = :historyId")
    void updateVirtualPath(@Param("historyId") Long historyId, @Param("virtualPath") String virtualPath);
}
