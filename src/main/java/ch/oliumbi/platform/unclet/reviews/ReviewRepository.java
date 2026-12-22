package ch.oliumbi.platform.unclet.reviews;

import jakarta.persistence.LockModeType;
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

@Repository("uncletReviewRepository")
public interface ReviewRepository extends JpaRepository<ReviewEntity, UUID>,
        JpaSpecificationExecutor<ReviewEntity> {

    Page<ReviewEntity> findByVisibleTrue(Pageable pageable);

    // Lock the row before comparing updatedAt for optimistic conflicts.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ReviewEntity r where r.id = :id")
    Optional<ReviewEntity> findForUpdate(@Param("id") UUID id);
}
