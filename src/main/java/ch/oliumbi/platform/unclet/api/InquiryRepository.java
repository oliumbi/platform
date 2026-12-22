package ch.oliumbi.platform.unclet.api;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface InquiryRepository extends JpaRepository<InquiryEntity, UUID> {

    Optional<InquiryEntity> findBySubmissionId(UUID submissionId);
}
