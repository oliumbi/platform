package ch.oliumbi.platform.zelglihof.products;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<ProductEntity, UUID>, JpaSpecificationExecutor<ProductEntity> {

    // The reservation window is evaluated by the database clock so public
    // reads and the write path cannot disagree at a window edge.
    @Query(value = """
            SELECT (starts_at IS NULL OR starts_at <= now())
               AND (ends_at IS NULL OR ends_at >= now())
            FROM zelglihof.product
            WHERE id = :id
            """, nativeQuery = true)
    boolean isReservationWindowOpen(@Param("id") UUID id);

    // Studio edits use pessimistic locking so the optimistic updatedAt token
    // check and the write are serialized against concurrent editors.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM ProductEntity p WHERE p.id = :id")
    Optional<ProductEntity> findLockedById(@Param("id") UUID id);
}
