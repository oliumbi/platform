package ch.oliumbi.platform.unclet.inquiries;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InquiryRepository extends JpaRepository<InquiryEntity, UUID> {

    Optional<InquiryEntity> findBySubmissionId(UUID submissionId);
}
