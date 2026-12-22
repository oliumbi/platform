package ch.oliumbi.platform.zelglihof;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ProductReservationRepository extends JpaRepository<ProductReservationEntity, UUID> {

    boolean existsBySubmissionId(UUID submissionId);
}
