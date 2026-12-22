package ch.oliumbi.platform.zelglihof.reservations;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductReservationRepository extends JpaRepository<ProductReservationEntity, UUID> {

    boolean existsBySubmissionId(UUID submissionId);
}
