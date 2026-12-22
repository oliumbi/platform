package ch.oliumbi.platform.jublawoma.donations;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DonationCommitmentRepository extends JpaRepository<DonationCommitmentEntity, UUID> {

    Page<DonationCommitmentEntity> findByDonationId(UUID donationId, Pageable pageable);

    @Query("""
            SELECT c FROM DonationCommitmentEntity c
            WHERE LOWER(c.name) LIKE LOWER(:pattern) ESCAPE '\\'
            """)
    Page<DonationCommitmentEntity> searchByName(@Param("pattern") String pattern, Pageable pageable);

    @Query("""
            SELECT c FROM DonationCommitmentEntity c
            WHERE c.donationId = :donationId
              AND LOWER(c.name) LIKE LOWER(:pattern) ESCAPE '\\'
            """)
    Page<DonationCommitmentEntity> searchByDonationIdAndName(@Param("donationId") UUID donationId,
                                                             @Param("pattern") String pattern,
                                                             Pageable pageable);
}
