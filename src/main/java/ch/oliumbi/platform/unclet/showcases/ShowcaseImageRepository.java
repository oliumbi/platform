package ch.oliumbi.platform.unclet.showcases;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository("uncletShowcaseImageRepository")
public interface ShowcaseImageRepository
        extends JpaRepository<ShowcaseImageEntity, ShowcaseImageId>, JpaSpecificationExecutor<ShowcaseImageEntity> {

    List<ShowcaseImageEntity> findByIdShowcaseIdOrderByCreatedAtAscIdImageIdAsc(UUID showcaseId);

    @Query("select i from ShowcaseImageEntity i where i.id.showcaseId = :showcaseId")
    Page<ShowcaseImageEntity> findByShowcaseId(@Param("showcaseId") UUID showcaseId, Pageable pageable);

    // Lock the composite-key row before checking updatedAt for optimistic conflicts.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from ShowcaseImageEntity i where i.id = :id")
    Optional<ShowcaseImageEntity> findForUpdate(@Param("id") ShowcaseImageId id);
}
