package sk.iway.iwcm.system.elfinder;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import sk.iway.iwcm.common.FileIndexerTools;

@Repository
public interface FolderPropertiesRepository extends JpaRepository<FolderPropertiesEntity, Long>, JpaSpecificationExecutor<FolderPropertiesEntity> {
    Optional<FolderPropertiesEntity> findByDirUrl(String dirUrl);

    /** Applies a folder dialog's changes to the current row in one transaction. */
    @Transactional
    default FolderPropertiesEntity saveForDirectory(String dirUrl, Long expectedId, Consumer<FolderPropertiesEntity> changes) {
        FolderPropertiesEntity stored = findByDirUrl(dirUrl).orElseGet(FolderPropertiesEntity::new);
        if (expectedId != null && expectedId > 0 && !expectedId.equals(stored.getId())) {
            throw new IllegalArgumentException("Folder properties ID does not match the directory");
        }
        if (stored.getId() == null) {
            stored.setDirUrl(dirUrl);
            List<String> directories = FileIndexerTools.getDirectoryAndParents(dirUrl);
            // The new directory has no settings yet, so start with its parent.
            for (int i = 1; i < directories.size(); i++) {
                Optional<FolderPropertiesEntity> parent = findByDirUrl(directories.get(i));
                if (parent.isPresent()) {
                    stored.setIndexFullText(parent.get().isIndexFullText());
                    break;
                }
            }
        }
        changes.accept(stored);
        return save(stored);
    }

    // Both arguments are LIKE patterns escaped by the caller; parameter binding alone does not escape wildcards.
    // Keep ESCAPE '!' aligned with FolderPropertiesService; only subtreePattern adds an intentional trailing '%'.
    @Transactional
    @Modifying
    @Query(value = "DELETE FROM FolderPropertiesEntity fpe WHERE lower(fpe.dirUrl) LIKE :dirUrl ESCAPE '!' OR lower(fpe.dirUrl) LIKE :subtree ESCAPE '!'")
    public void deleteByPathOrDescendants(@Param("dirUrl") String exactPattern, @Param("subtree") String subtreePattern);
}
