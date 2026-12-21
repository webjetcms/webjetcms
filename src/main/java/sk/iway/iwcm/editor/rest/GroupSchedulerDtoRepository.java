package sk.iway.iwcm.editor.rest;

import java.util.Optional;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/** Accesses folder history, scheduled changes and approval requests stored in the same table. */
@Repository
public interface GroupSchedulerDtoRepository extends JpaRepository<GroupSchedulerDto, Long>, JpaSpecificationExecutor<GroupSchedulerDto> {

    Page<GroupSchedulerDto> findAllByGroupIdAndWhenToPublishIsNotNull(Pageable pageable, Long groupId);

    Page<GroupSchedulerDto> findAllByGroupIdAndWhenToPublishIsNull(Pageable pageable, Long groupId1);

    //get latest scheduler/history for group
    GroupSchedulerDto findFirstByGroupIdAndWhenToPublishNullOrderBySaveDateDesc(Long groupId);

    /** A historical parent link for reconstructing a folder's original upload path. */
    interface GroupParent {
        Integer getGroupId();
        Integer getParentGroupId();
    }

    /**
     * Excludes scheduled, pending and rejected moves so a proposed parent cannot redirect media cleanup.
     * Cleanup uses the first row for each folder, with the higher history ID winning equal save times.
     *
     * @param ids folders moved directly under a Trash root
     * @return historical parent links ordered by save time and history ID, newest first
     */
    @Query("SELECT h.groupId AS groupId, h.parentGroupId AS parentGroupId FROM GroupSchedulerDto h "
        + "WHERE h.groupId IN :ids AND h.whenToPublish IS NULL AND h.awaitingApprove IS NULL AND h.disapprovedBy IS NULL "
        + "ORDER BY h.saveDate DESC, h.id DESC")
    List<GroupParent> findParentsForRecovery(@Param("ids") List<Integer> ids);

    //find all pending approval records for a group (awaiting_approve IS NOT NULL)
    java.util.List<GroupSchedulerDto> findByGroupIdAndAwaitingApproveIsNotNull(Integer groupId);

    java.util.List<GroupSchedulerDto> findAll(Specification<GroupSchedulerDto> spec);

    //secure lookup during approve action - only records that are actually pending approval
    Optional<GroupSchedulerDto> findByIdAndAwaitingApproveIsNotNull(Long id);

    //get MAX id where awaitingApprove is null OR (awaitingApprove is not null AND disapprovedBy is not null)
    @Query("SELECT MAX(g.id) FROM GroupSchedulerDto g WHERE g.groupId = :groupId AND g.awaitingApprove IS NULL AND g.disapprovedBy IS NULL")
    Long findActualUsedGroupScheduler(@Param("groupId") Integer groupId);

    Optional<GroupSchedulerDto> findByIdAndIsDeleteFalse(Long id);
    Optional<GroupSchedulerDto> findByIdAndIsDeleteTrue(Long id);

    // Number of scheduler records for group
    Integer countByGroupId(Integer groupId);
}
