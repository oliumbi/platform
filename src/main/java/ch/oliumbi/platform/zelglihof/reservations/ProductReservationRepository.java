package ch.oliumbi.platform.zelglihof.reservations;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductReservationRepository extends JpaRepository<ProductReservationEntity, UUID>,
        JpaSpecificationExecutor<ProductReservationEntity> {

    boolean existsBySubmissionId(UUID submissionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM ProductReservationEntity r WHERE r.id = :id")
    Optional<ProductReservationEntity> findLockedById(@Param("id") UUID id);
}
